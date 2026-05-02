package org.woo.payment.infrastructure.persistence.product

import org.springframework.data.jpa.repository.JpaRepository

interface PaymentProductRepository : JpaRepository<PaymentProductEntity, String> {
    fun findByApplicationIdAndProductCode(applicationId: String, productCode: String): PaymentProductEntity?
    fun findAllByApplicationIdAndStatus(applicationId: String, status: String): List<PaymentProductEntity>
}

interface PaymentPriceRepository : JpaRepository<PaymentPriceEntity, String> {
    fun findAllByProductId(productId: String): List<PaymentPriceEntity>
    fun findByProductIdAndProvider(productId: String, provider: String): List<PaymentPriceEntity>
}

interface PaymentStoreSkuMapRepository : JpaRepository<PaymentStoreSkuMapEntity, String> {
    fun findByProviderAndStoreSkuAndBundleIdOrPackage(
        provider: String,
        storeSku: String,
        bundleIdOrPackage: String,
    ): PaymentStoreSkuMapEntity?

    fun findAllByProductIdAndProvider(productId: String, provider: String): List<PaymentStoreSkuMapEntity>
}

interface PaymentProductEntitlementRepository : JpaRepository<PaymentProductEntitlementEntity, String> {
    fun findAllByProductId(productId: String): List<PaymentProductEntitlementEntity>
}
