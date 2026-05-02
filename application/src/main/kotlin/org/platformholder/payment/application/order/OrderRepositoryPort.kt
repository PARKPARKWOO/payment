package org.platformholder.payment.application.order

import org.platformholder.payment.domain.money.Money
import org.platformholder.payment.domain.order.OrderStatus
import java.time.Instant

/**
 * Order persistence port (hexagonal). 인프라가 JPA repository로 구현.
 *
 * 본 port의 메서드는 **Phase A/C 짧은 TX 안에서만** 호출. 외부 Provider 호출(P3)은
 * UseCase가 직접 PaymentProvider port로 호출 — Repository와 PaymentProvider는 서로 모른다.
 */
interface OrderRepositoryPort {

    /** Phase A — idempotency_key 조회 (P2 멱등 응답). */
    fun findByIdempotencyKey(applicationId: String, userId: String, idempotencyKey: String): OrderSnapshot?

    /** Phase A — providerOrderId 조회 (Toss webhook 선행 도착 케이스). */
    fun findByProviderAndProviderOrderId(provider: String, providerOrderId: String): OrderSnapshot?

    /** P7 — SELECT FOR UPDATE. Phase A/C에서 row lock. */
    fun findByIdForUpdate(orderId: String): OrderSnapshot?

    /** Phase A — 신규 PENDING order 생성. */
    fun saveNew(order: NewOrder): OrderSnapshot

    /** Phase A/C — status 전이 + provider_order_id 갱신. version 증가. */
    fun updateStatus(
        orderId: String,
        expectedVersion: Int,
        nextStatus: OrderStatus,
        providerOrderId: String? = null,
        paidAt: Instant? = null,
        failedAt: Instant? = null,
    ): OrderSnapshot
}

/**
 * Order 스냅샷 (UseCase가 도메인 로직 적용 시 읽는 값). JPA entity와 분리 — 도메인 모듈이
 * infrastructure를 모르도록.
 */
data class OrderSnapshot(
    val id: String,
    val applicationId: String,
    val userId: String,
    val productId: String,
    val priceId: String,
    val subscriptionId: String?,
    val channel: String,
    val kind: String,
    val status: OrderStatus,
    val amount: Money,
    val provider: String,
    val providerOrderId: String?,
    val providerPurchaseToken: String?,
    val idempotencyKey: String?,
    val version: Int,
    val createdAt: Instant,
    val updatedAt: Instant,
)

data class NewOrder(
    val id: String,
    val applicationId: String,
    val userId: String,
    val productId: String,
    val priceId: String,
    val subscriptionId: String?,
    val channel: String,
    val kind: String,
    val amount: Money,
    val provider: String,
    val providerOrderId: String? = null,
    val providerPurchaseToken: String? = null,
    val idempotencyKey: String?,
    val createdAt: Instant,
)
