package org.woo.payment.infrastructure.persistence.product

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * §7.3 payment_product_entitlement — 상품이 부여하는 entitlement 매핑.
 */
@Entity
@Table(name = "payment_product_entitlement")
class PaymentProductEntitlementEntity(
    @Id @Column(name = "id", length = 36)
    val id: String,

    @Column(name = "product_id", length = 36, nullable = false)
    val productId: String,

    @Column(name = "entitlement_code", length = 100, nullable = false)
    val entitlementCode: String, // REMOVE_ADS / BBR_PLUS / MV_PLUS

    @Column(name = "duration_policy", length = 30, nullable = false)
    val durationPolicy: String, // SUBSCRIPTION_PERIOD / LIFETIME / DAYS

    @Column(name = "duration_days")
    val durationDays: Int? = null, // DAYS일 때만

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,
)
