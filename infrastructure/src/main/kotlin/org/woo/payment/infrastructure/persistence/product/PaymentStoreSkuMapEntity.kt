package org.woo.payment.infrastructure.persistence.product

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * §7.2b payment_store_sku_map — 우리 product_code ↔ Apple/Google 콘솔 SKU 매핑 (★ IAP 필수).
 *
 * store_product_type으로 어댑터가 검증/acknowledge API를 분기.
 */
@Entity
@Table(name = "payment_store_sku_map")
class PaymentStoreSkuMapEntity(
    @Id @Column(name = "id", length = 36)
    val id: String,

    @Column(name = "product_id", length = 36, nullable = false)
    val productId: String,

    @Column(name = "provider", length = 30, nullable = false)
    val provider: String, // APPLE_IAP / GOOGLE_PLAY

    @Column(name = "store_sku", length = 200, nullable = false)
    val storeSku: String,

    @Column(name = "bundle_id_or_package", length = 200, nullable = false)
    val bundleIdOrPackage: String,

    @Column(name = "store_product_type", length = 40, nullable = false)
    val storeProductType: String,
    // Apple: CONSUMABLE / NON_CONSUMABLE / NON_RENEWING_SUBSCRIPTION / AUTO_RENEWABLE_SUBSCRIPTION
    // Google: INAPP_NON_CONSUMABLE / INAPP_CONSUMABLE / SUBS / SUBS_PREPAID

    @Column(name = "status", length = 20, nullable = false)
    var status: String,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,
)
