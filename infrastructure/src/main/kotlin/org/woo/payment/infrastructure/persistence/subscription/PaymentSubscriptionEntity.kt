package org.woo.payment.infrastructure.persistence.subscription

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.platformholder.payment.domain.subscription.SubscriptionStatus
import java.time.Instant

/**
 * §7.6 payment_subscription. provider_subscription_id는 "현재 활성 Provider 식별자".
 * Top-up 시 새 token으로 갱신 (옛 token은 audit_log + Phase 1 known issues §18.5 token_history).
 */
@Entity
@Table(name = "payment_subscription")
class PaymentSubscriptionEntity(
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

    @Column(name = "channel", length = 20, nullable = false)
    val channel: String, // WEB / IOS / ANDROID

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 30, nullable = false)
    var status: SubscriptionStatus,

    @Column(name = "current_period_start", nullable = false)
    var currentPeriodStart: Instant,

    @Column(name = "current_period_end", nullable = false)
    var currentPeriodEnd: Instant,

    @Column(name = "expected_next_renewal_at")
    var expectedNextRenewalAt: Instant? = null,

    @Column(name = "grace_expires_at")
    var graceExpiresAt: Instant? = null,

    @Column(name = "cancel_at_period_end", nullable = false)
    var cancelAtPeriodEnd: Boolean = false,

    @Column(name = "canceled_at")
    var canceledAt: Instant? = null,

    @Column(name = "revoked_at")
    var revokedAt: Instant? = null,

    @Column(name = "cancel_reason", length = 100)
    var cancelReason: String? = null,

    @Column(name = "provider", length = 30, nullable = false)
    val provider: String,

    @Column(name = "provider_subscription_id", length = 200)
    var providerSubscriptionId: String? = null,
    // 현재 활성 식별자 — Toss billingKey / Apple originalTransactionId / Google purchaseToken (top-up 시 갱신)

    @Version
    @Column(name = "version", nullable = false)
    var version: Int = 0,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,
)
