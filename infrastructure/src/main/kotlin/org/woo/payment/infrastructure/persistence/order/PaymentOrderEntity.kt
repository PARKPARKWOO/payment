package org.woo.payment.infrastructure.persistence.order

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.platformholder.payment.domain.order.OrderStatus
import java.time.Instant

/**
 * §7.4 payment_order. 핵심 식별자:
 *  - provider_order_id: 각 주문 단위 고유 (Toss orderId / Apple transactionId / Google orderId(GPA))
 *  - provider_purchase_token: Google 전용. INITIAL은 unique, RENEWAL은 같은 token 공유 (kind 한정 unique)
 *
 * acknowledge_status / acknowledge_api_target은 Google Phase D 전용.
 */
@Entity
@Table(name = "payment_order")
class PaymentOrderEntity(
    @Id @Column(name = "id", length = 36)
    val id: String,

    @Column(name = "application_id", length = 36, nullable = false)
    val applicationId: String,

    @Column(name = "user_id", length = 36, nullable = false)
    val userId: String,

    @Column(name = "product_id", length = 36, nullable = false)
    val productId: String,

    @Column(name = "price_id", length = 36, nullable = false)
    val priceId: String,

    @Column(name = "subscription_id", length = 36)
    var subscriptionId: String? = null,

    @Column(name = "channel", length = 20, nullable = false)
    val channel: String, // WEB / IOS / ANDROID

    @Column(name = "kind", length = 20, nullable = false)
    val kind: String, // INITIAL / RENEWAL

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 30, nullable = false)
    var status: OrderStatus,

    @Column(name = "amount", nullable = false)
    val amount: Long,

    @Column(name = "currency", length = 3, nullable = false)
    val currency: String,

    @Column(name = "provider", length = 30, nullable = false)
    val provider: String,

    @Column(name = "provider_order_id", length = 200)
    var providerOrderId: String? = null,

    @Column(name = "provider_purchase_token", length = 200)
    var providerPurchaseToken: String? = null,

    @Column(name = "idempotency_key", length = 100)
    val idempotencyKey: String? = null,

    @Version
    @Column(name = "version", nullable = false)
    var version: Int = 0,

    // === Google Phase D acknowledge 필드 (다른 Provider는 NULL) ===
    @Column(name = "acknowledge_status", length = 20)
    var acknowledgeStatus: String? = null,
    // NOT_REQUIRED / PENDING / RETRYING / COMPLETED / FAILED

    @Column(name = "acknowledge_api_target", length = 20)
    var acknowledgeApiTarget: String? = null,
    // PRODUCTS / SUBSCRIPTIONS

    @Column(name = "acknowledge_attempts", nullable = false)
    var acknowledgeAttempts: Int = 0,

    @Column(name = "next_acknowledge_attempt_at")
    var nextAcknowledgeAttemptAt: Instant? = null,

    @Column(name = "acknowledged_at")
    var acknowledgedAt: Instant? = null,

    @Column(name = "last_acknowledge_error", length = 500)
    var lastAcknowledgeError: String? = null,

    // === 시점 컬럼 ===
    @Column(name = "paid_at")
    var paidAt: Instant? = null,

    @Column(name = "failed_at")
    var failedAt: Instant? = null,

    @Column(name = "canceled_at")
    var canceledAt: Instant? = null,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,
)
