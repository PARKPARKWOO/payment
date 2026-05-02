package org.woo.payment.infrastructure.persistence.product

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * §7.2 payment_price. P4 — amount는 Long(minor unit) + currency 별도 컬럼.
 *
 * 같은 product가 채널별 가격 다를 수 있으므로 product × provider × currency 단위로 row.
 */
@Entity
@Table(name = "payment_price")
class PaymentPriceEntity(
    @Id @Column(name = "id", length = 36)
    val id: String,

    @Column(name = "product_id", length = 36, nullable = false)
    val productId: String,

    @Column(name = "price_code", length = 100, nullable = false)
    val priceCode: String,

    @Column(name = "currency", length = 3, nullable = false)
    val currency: String,

    @Column(name = "amount", nullable = false)
    val amount: Long, // P4 minor unit (KRW=원, USD=cent)

    @Column(name = "billing_period", length = 20, nullable = false)
    val billingPeriod: String, // MONTH / YEAR / NONE

    @Column(name = "provider", length = 30, nullable = false)
    val provider: String,

    @Column(name = "provider_product_id", length = 200)
    val providerProductId: String? = null,

    @Column(name = "provider_price_id", length = 200)
    val providerPriceId: String? = null,

    @Column(name = "status", length = 20, nullable = false)
    var status: String,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,
)
