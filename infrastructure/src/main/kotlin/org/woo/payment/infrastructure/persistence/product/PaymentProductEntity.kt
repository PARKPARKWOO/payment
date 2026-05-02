package org.woo.payment.infrastructure.persistence.product

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * §7.1 payment_product.
 *
 * (application_id, product_code) unique. status는 ACTIVE/INACTIVE/ARCHIVED.
 * Phase 1: 광고제거 4종은 ACTIVE, 구독 4종은 INACTIVE seed.
 */
@Entity
@Table(name = "payment_product")
class PaymentProductEntity(
    @Id
    @Column(name = "id", length = 36)
    val id: String,

    @Column(name = "application_id", length = 36, nullable = false)
    val applicationId: String,

    @Column(name = "product_code", length = 100, nullable = false)
    val productCode: String,

    @Column(name = "type", length = 40, nullable = false)
    val type: String, // SUBSCRIPTION / NON_RENEWING_SUBSCRIPTION / NON_CONSUMABLE / CONSUMABLE / DONATION

    @Column(name = "name", length = 100, nullable = false)
    val name: String,

    @Column(name = "description", length = 500)
    val description: String? = null,

    @Column(name = "status", length = 20, nullable = false)
    var status: String, // ACTIVE / INACTIVE / ARCHIVED

    @Column(name = "metadata_json", columnDefinition = "json")
    var metadataJson: String? = null,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,
)
