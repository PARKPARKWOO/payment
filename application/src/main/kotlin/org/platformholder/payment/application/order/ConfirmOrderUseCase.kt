package org.platformholder.payment.application.order

import org.platformholder.payment.application.provider.ConfirmRequest
import org.platformholder.payment.application.provider.PaymentProvider
import org.platformholder.payment.application.provider.ProviderPayload
import org.platformholder.payment.domain.audit.ActorType
import org.platformholder.payment.domain.audit.AuditEntry
import org.platformholder.payment.domain.money.Money
import org.platformholder.payment.domain.order.OrderStatus
import java.time.Instant
import java.util.UUID

/**
 * Order confirm 유스케이스 — PRD §6.1 Toss 웹 PG 3-phase + §2.5 P3 외부 호출 트랜잭션 밖.
 *
 * Phase A (TX): SELECT FOR UPDATE → 멱등 응답 / amount·providerOrderId 검증 / 상태 예약
 * Phase B (no TX): Provider HTTP 호출 (Toss confirm)
 * Phase C (TX): 응답 검증 → status=PAID + transaction insert + entitlement grant + outbox + audit
 */
class ConfirmOrderUseCase(
    private val orders: OrderRepositoryPort,
    private val paymentProvider: PaymentProvider,
    private val entitlementWriter: EntitlementWritePort,
    private val outboxWriter: OutboxWritePort,
    private val auditWriter: AuditWritePort,
    private val transactionRunner: TransactionRunner,
    /** 도메인이 product → entitlements 매핑을 결정 (caller 주입). */
    private val entitlementPlanner: (OrderSnapshot) -> List<EntitlementToGrant>,
) {

    fun execute(command: ConfirmOrderCommand): ConfirmOrderResult {
        // === Phase A: 짧은 TX — 검증 + 상태 예약 + audit ===
        val phaseA: PhaseAOutcome = transactionRunner.run {
            val current = orders.findByIdForUpdate(command.orderId)
                ?: throw OrderNotFoundException(command.orderId)

            // P2 멱등 — 이미 PAID면 즉시 종료
            if (current.status == OrderStatus.PAID) {
                return@run PhaseAOutcome.AlreadyPaid(current)
            }

            // amount 검증
            if (current.amount != command.amount) {
                throw InvalidOrderAmountException(expected = current.amount, actual = command.amount)
            }
            // providerOrderId 검증
            if (current.providerOrderId != null && current.providerOrderId != command.providerOrderId) {
                throw ProviderOrderMismatchException(
                    expected = current.providerOrderId,
                    actual = command.providerOrderId,
                )
            }

            // status: PENDING → AWAITING_CONFIRM (P6)
            current.status.transitionTo(OrderStatus.AWAITING_CONFIRM)
            val reserved = orders.updateStatus(
                orderId = current.id,
                expectedVersion = current.version,
                nextStatus = OrderStatus.AWAITING_CONFIRM,
            )
            auditWriter.append(
                AuditEntry(
                    aggregateType = "ORDER",
                    aggregateId = current.id,
                    action = "AWAITING_CONFIRM",
                    actorType = ActorType.USER,
                    actorId = current.userId,
                    occurredAt = command.now,
                ),
            )
            PhaseAOutcome.Reserved(reserved)
        }

        if (phaseA is PhaseAOutcome.AlreadyPaid) {
            return ConfirmOrderResult.AlreadyPaid(phaseA.snapshot)
        }
        val reserved = (phaseA as PhaseAOutcome.Reserved).snapshot

        // === Phase B: TX 밖 — Provider 호출 ===
        val confirmResult = paymentProvider.confirm(
            ConfirmRequest(
                orderId = reserved.id,
                expectedAmount = reserved.amount,
                providerPayload = ProviderPayload.Toss(
                    paymentKey = command.providerPaymentKey,
                    providerOrderId = command.providerOrderId,
                ),
            ),
        )

        // Provider 응답 amount 한 번 더 대조 (P3 invariant — TX 밖에서 빠르게 fail-fast)
        if (confirmResult.approvedAmount != reserved.amount) {
            throw InvalidOrderAmountException(
                expected = reserved.amount,
                actual = confirmResult.approvedAmount,
            )
        }

        // === Phase C: 짧은 TX — 확정 + grant + outbox + audit ===
        return transactionRunner.run {
            val locked = orders.findByIdForUpdate(reserved.id)
                ?: throw OrderNotFoundException(reserved.id)

            // 멱등 — Phase B 도중 webhook이 PAID 만들었으면 같은 결과 반환
            if (locked.status == OrderStatus.PAID) {
                return@run ConfirmOrderResult.AlreadyPaid(locked)
            }

            val finalized = orders.updateStatus(
                orderId = locked.id,
                expectedVersion = locked.version,
                nextStatus = OrderStatus.PAID,
                providerOrderId = command.providerOrderId,
                paidAt = command.now,
            )

            // entitlement grants
            entitlementPlanner(finalized).forEach { plan ->
                entitlementWriter.insertGrant(
                    NewEntitlementGrant(
                        id = UUID.randomUUID().toString(),
                        applicationId = finalized.applicationId,
                        userId = finalized.userId,
                        entitlementCode = plan.entitlementCode,
                        sourceType = "ORDER",
                        sourceId = finalized.id,
                        startsAt = command.now,
                        expiresAt = plan.expiresAt,
                        createdAt = command.now,
                    ),
                )
                outboxWriter.insert(
                    NewOutboxEvent(
                        id = UUID.randomUUID().toString(),
                        aggregateType = "ENTITLEMENT_GRANT",
                        aggregateId = finalized.id,
                        eventType = "ENTITLEMENT_GRANTED",
                        payloadJson = """{"orderId":"${finalized.id}","code":"${plan.entitlementCode}"}""",
                        createdAt = command.now,
                    ),
                )
            }

            outboxWriter.insert(
                NewOutboxEvent(
                    id = UUID.randomUUID().toString(),
                    aggregateType = "ORDER",
                    aggregateId = finalized.id,
                    eventType = "ORDER_PAID",
                    payloadJson = """{"orderId":"${finalized.id}","amount":${finalized.amount.amount}}""",
                    createdAt = command.now,
                ),
            )

            auditWriter.append(
                AuditEntry(
                    aggregateType = "ORDER",
                    aggregateId = finalized.id,
                    action = "ORDER_PAID",
                    actorType = ActorType.USER,
                    actorId = finalized.userId,
                    metadataJson = """{"providerPaymentKey":"${confirmResult.providerPaymentKey}"}""",
                    occurredAt = command.now,
                ),
            )

            ConfirmOrderResult.Confirmed(finalized)
        }
    }

    private sealed class PhaseAOutcome {
        data class AlreadyPaid(val snapshot: OrderSnapshot) : PhaseAOutcome()
        data class Reserved(val snapshot: OrderSnapshot) : PhaseAOutcome()
    }
}

data class ConfirmOrderCommand(
    val orderId: String,
    val providerPaymentKey: String,
    val providerOrderId: String,
    val amount: Money,
    val now: Instant,
)

sealed class ConfirmOrderResult {
    abstract val order: OrderSnapshot

    data class Confirmed(override val order: OrderSnapshot) : ConfirmOrderResult()
    data class AlreadyPaid(override val order: OrderSnapshot) : ConfirmOrderResult()
}

data class EntitlementToGrant(
    val entitlementCode: String,
    val expiresAt: Instant?,
)

class OrderNotFoundException(val orderId: String) : RuntimeException("Order not found: $orderId")

class InvalidOrderAmountException(
    val expected: Money,
    val actual: Money,
) : RuntimeException("Order amount mismatch: expected=$expected actual=$actual")

class ProviderOrderMismatchException(
    val expected: String?,
    val actual: String,
) : RuntimeException("Provider order id mismatch: expected=$expected actual=$actual")
