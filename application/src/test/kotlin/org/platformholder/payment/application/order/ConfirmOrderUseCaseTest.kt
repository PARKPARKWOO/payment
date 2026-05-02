package org.platformholder.payment.application.order

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.platformholder.payment.application.provider.ConfirmRequest
import org.platformholder.payment.application.provider.ConfirmResult
import org.platformholder.payment.application.provider.PaymentProvider
import org.platformholder.payment.application.provider.ProviderPayload
import org.platformholder.payment.application.provider.RefundRequest
import org.platformholder.payment.application.provider.RefundResult
import org.platformholder.payment.domain.audit.AuditEntry
import org.platformholder.payment.domain.money.Money
import org.platformholder.payment.domain.order.IllegalStateTransitionException
import org.platformholder.payment.domain.order.OrderStatus
import org.platformholder.payment.domain.provider.ProviderType
import java.time.Instant

/**
 * ConfirmOrderUseCase 3-phase 검증 (PRD §6.1, §2.5 P3).
 *
 * 핵심 invariants:
 *  P1: order 상태 진실은 우리 DB. Phase C 결과로 결정
 *  P2: idempotency_key 중복 시 같은 응답
 *  P3: Provider 호출은 Phase B (트랜잭션 밖)
 *  P6: 비합법 전이 차단
 *  P8: audit_log Phase A·C 모두 기록
 */
class ConfirmOrderUseCaseTest : DescribeSpec({

    val now = Instant.parse("2026-05-02T00:00:00Z")
    val applicationId = "mv-app"
    val userId = "user-1"
    val orderId = "order-uuid"

    fun seed(status: OrderStatus = OrderStatus.PENDING, version: Int = 0): OrderSnapshot =
        OrderSnapshot(
            id = orderId,
            applicationId = applicationId,
            userId = userId,
            productId = "product-uuid",
            priceId = "price-uuid",
            subscriptionId = null,
            channel = "WEB",
            kind = "INITIAL",
            status = status,
            amount = Money.krw(7_900),
            provider = "TOSS",
            providerOrderId = "MV-2026-abc",
            providerPurchaseToken = null,
            idempotencyKey = "client-key-1",
            version = version,
            createdAt = now.minusSeconds(60),
            updatedAt = now.minusSeconds(60),
        )

    describe("ConfirmOrderUseCase") {

        context("Phase A — 멱등 응답 (P2)") {
            it("이미 PAID 상태면 Provider 호출 없이 success 반환") {
                val orders = FakeOrderRepository(seed(status = OrderStatus.PAID))
                val provider = SpyProvider()
                val useCase = useCase(orders, provider)

                val result = useCase.execute(
                    ConfirmOrderCommand(
                        orderId = orderId,
                        providerPaymentKey = "pk-1",
                        providerOrderId = "MV-2026-abc",
                        amount = Money.krw(7_900),
                        now = now,
                    ),
                )

                result.shouldBeInstanceOf<ConfirmOrderResult.AlreadyPaid>()
                provider.confirmCalls shouldBe 0 // Phase B 진입 안 함
            }

            it("PENDING이면 status를 AWAITING_CONFIRM으로 예약 후 Phase B 진입") {
                val initial = seed(status = OrderStatus.PENDING)
                val orders = FakeOrderRepository(initial)
                val provider = SpyProvider { defaultConfirmResult(now) }
                val useCase = useCase(orders, provider)

                useCase.execute(
                    ConfirmOrderCommand(
                        orderId = orderId,
                        providerPaymentKey = "pk-1",
                        providerOrderId = "MV-2026-abc",
                        amount = Money.krw(7_900),
                        now = now,
                    ),
                )

                // Phase A 결과: AWAITING_CONFIRM이 record됐어야 함
                val statusHistory = orders.statusHistory
                statusHistory[0] shouldBe OrderStatus.AWAITING_CONFIRM // Phase A
                statusHistory[1] shouldBe OrderStatus.PAID             // Phase C (provider 응답 반영)
                provider.confirmCalls shouldBe 1 // Phase B 진입
            }
        }

        context("Phase A — amount/providerOrderId 검증") {
            it("amount 불일치는 INVALID_ORDER_AMOUNT, Provider 호출 안 함") {
                val orders = FakeOrderRepository(seed())
                val provider = SpyProvider()
                val useCase = useCase(orders, provider)

                val ex = shouldThrow<InvalidOrderAmountException> {
                    useCase.execute(
                        ConfirmOrderCommand(
                            orderId = orderId,
                            providerPaymentKey = "pk-1",
                            providerOrderId = "MV-2026-abc",
                            amount = Money.krw(99_999), // DB는 7_900
                            now = now,
                        ),
                    )
                }
                ex.expected shouldBe Money.krw(7_900)
                ex.actual shouldBe Money.krw(99_999)
                provider.confirmCalls shouldBe 0
            }

            it("providerOrderId 불일치도 검증 차단") {
                val orders = FakeOrderRepository(seed())
                val provider = SpyProvider()
                val useCase = useCase(orders, provider)

                shouldThrow<ProviderOrderMismatchException> {
                    useCase.execute(
                        ConfirmOrderCommand(
                            orderId = orderId,
                            providerPaymentKey = "pk-1",
                            providerOrderId = "wrong-order",
                            amount = Money.krw(7_900),
                            now = now,
                        ),
                    )
                }
                provider.confirmCalls shouldBe 0
            }
        }

        context("Phase B — Provider 호출 트랜잭션 밖 (P3)") {
            it("Phase B 호출 중에는 TX 활성 아님 — TransactionRunner 람다 외부에서 실행") {
                val orders = FakeOrderRepository(seed())
                val tx = TrackingTransactionRunner()
                val provider = SpyProvider {
                    // Provider 호출 시점에 TX가 활성이면 결함
                    if (tx.inTransaction) error("Provider invoked inside transaction (P3 violation)")
                    defaultConfirmResult(now)
                }
                val useCase = useCase(orders, provider, tx = tx)

                useCase.execute(
                    ConfirmOrderCommand(
                        orderId = orderId,
                        providerPaymentKey = "pk-1",
                        providerOrderId = "MV-2026-abc",
                        amount = Money.krw(7_900),
                        now = now,
                    ),
                )

                tx.transactionCount shouldBe 2 // Phase A + Phase C
            }
        }

        context("Phase C — 확정 + grant + outbox + audit") {
            it("성공 시 PAID 전이 + entitlement_grant insert + outbox + audit") {
                val orders = FakeOrderRepository(seed())
                val grants = FakeEntitlementWriter()
                val outbox = FakeOutboxWriter()
                val audit = FakeAuditWriter()
                val provider = SpyProvider { defaultConfirmResult(now) }

                val useCase = useCase(
                    orders, provider,
                    grants = grants, outbox = outbox, audit = audit,
                    grantPlan = listOf(
                        EntitlementToGrant(
                            entitlementCode = "REMOVE_ADS",
                            expiresAt = null,
                        ),
                    ),
                )

                val result = useCase.execute(
                    ConfirmOrderCommand(
                        orderId = orderId,
                        providerPaymentKey = "pk-1",
                        providerOrderId = "MV-2026-abc",
                        amount = Money.krw(7_900),
                        now = now,
                    ),
                )

                result.shouldBeInstanceOf<ConfirmOrderResult.Confirmed>()
                grants.grants.size shouldBe 1
                grants.grants.first().entitlementCode shouldBe "REMOVE_ADS"
                outbox.events.size shouldBe 2 // ORDER_PAID + ENTITLEMENT_GRANTED
                audit.entries.any { it.action == "ORDER_PAID" } shouldBe true
                audit.entries.any { it.action == "AWAITING_CONFIRM" } shouldBe true // Phase A audit
            }
        }

        context("P6 비합법 전이 차단") {
            it("REFUNDED 상태에서 confirm 시도하면 IllegalStateTransition") {
                val orders = FakeOrderRepository(seed(status = OrderStatus.REFUNDED))
                val provider = SpyProvider()
                val useCase = useCase(orders, provider)

                shouldThrow<IllegalStateTransitionException> {
                    useCase.execute(
                        ConfirmOrderCommand(
                            orderId = orderId,
                            providerPaymentKey = "pk-1",
                            providerOrderId = "MV-2026-abc",
                            amount = Money.krw(7_900),
                            now = now,
                        ),
                    )
                }
            }
        }

        context("Order not found") {
            it("orderId 없으면 OrderNotFoundException") {
                val orders = FakeOrderRepository(snapshot = null)
                val provider = SpyProvider()
                val useCase = useCase(orders, provider)

                shouldThrow<OrderNotFoundException> {
                    useCase.execute(
                        ConfirmOrderCommand(
                            orderId = orderId,
                            providerPaymentKey = "pk-1",
                            providerOrderId = "MV-2026-abc",
                            amount = Money.krw(7_900),
                            now = now,
                        ),
                    )
                }
            }
        }
    }
})

// ============================================================
// Test fakes
// ============================================================

private fun useCase(
    orders: FakeOrderRepository,
    provider: SpyProvider,
    grants: FakeEntitlementWriter = FakeEntitlementWriter(),
    outbox: FakeOutboxWriter = FakeOutboxWriter(),
    audit: FakeAuditWriter = FakeAuditWriter(),
    tx: TransactionRunner = TransactionRunner.noop(),
    grantPlan: List<EntitlementToGrant> = emptyList(),
): ConfirmOrderUseCase = ConfirmOrderUseCase(
    orders = orders,
    paymentProvider = provider,
    entitlementWriter = grants,
    outboxWriter = outbox,
    auditWriter = audit,
    transactionRunner = tx,
    entitlementPlanner = { _ -> grantPlan },
)

private fun defaultConfirmResult(now: Instant): ConfirmResult = ConfirmResult(
    providerPaymentKey = "pk-1",
    approvedAmount = Money.krw(7_900),
    approvedAt = now,
    rawPayloadJson = "{}",
)

private class FakeOrderRepository(
    private var snapshot: OrderSnapshot?,
) : OrderRepositoryPort {
    val statusHistory = mutableListOf<OrderStatus>()

    override fun findByIdempotencyKey(applicationId: String, userId: String, idempotencyKey: String) = snapshot
    override fun findByProviderAndProviderOrderId(provider: String, providerOrderId: String) = snapshot
    override fun findByIdForUpdate(orderId: String): OrderSnapshot? = snapshot
    override fun saveNew(order: NewOrder): OrderSnapshot = throw NotImplementedError()

    override fun updateStatus(
        orderId: String,
        expectedVersion: Int,
        nextStatus: OrderStatus,
        providerOrderId: String?,
        paidAt: Instant?,
        failedAt: Instant?,
    ): OrderSnapshot {
        statusHistory += nextStatus
        snapshot = snapshot!!.copy(status = nextStatus, version = expectedVersion + 1)
        return snapshot!!
    }
}

private class SpyProvider(
    private val onConfirm: (ConfirmRequest) -> ConfirmResult = { error("not stubbed") },
) : PaymentProvider {
    override val type = ProviderType.TOSS
    var confirmCalls = 0
        private set

    override fun confirm(request: ConfirmRequest): ConfirmResult {
        confirmCalls++
        return onConfirm(request)
    }

    override fun refund(request: RefundRequest): RefundResult = error("not used in confirm flow")
}

private class FakeEntitlementWriter : EntitlementWritePort {
    val grants = mutableListOf<NewEntitlementGrant>()
    override fun insertGrant(grant: NewEntitlementGrant) {
        grants += grant
    }
}

private class FakeOutboxWriter : OutboxWritePort {
    val events = mutableListOf<NewOutboxEvent>()
    override fun insert(event: NewOutboxEvent) {
        events += event
    }
}

private class FakeAuditWriter : AuditWritePort {
    val entries = mutableListOf<AuditEntry>()
    override fun append(entry: AuditEntry) {
        entries += entry
    }
}

/** P3 검증용 — Provider 호출 시 TX 활성 여부 추적. */
private class TrackingTransactionRunner : TransactionRunner {
    var transactionCount = 0
        private set
    var inTransaction = false
        private set

    override fun <T> run(block: () -> T): T {
        transactionCount++
        inTransaction = true
        return try {
            block()
        } finally {
            inTransaction = false
        }
    }
}
