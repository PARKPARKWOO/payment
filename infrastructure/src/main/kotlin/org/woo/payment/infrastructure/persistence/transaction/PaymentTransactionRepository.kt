package org.woo.payment.infrastructure.persistence.transaction

import org.springframework.data.jpa.repository.JpaRepository

/**
 * append-only — DELETE/수정 메서드 제공 안 함 (P8).
 * UPDATE는 환불 시 새 row 추가로 표현.
 */
interface PaymentTransactionRepository : JpaRepository<PaymentTransactionEntity, String> {

    fun findByProviderAndProviderPaymentKey(
        provider: String,
        providerPaymentKey: String,
    ): PaymentTransactionEntity?

    fun findAllByOrderId(orderId: String): List<PaymentTransactionEntity>

    fun findAllBySubscriptionId(subscriptionId: String): List<PaymentTransactionEntity>

    fun findAllByOrderIdAndType(orderId: String, type: String): List<PaymentTransactionEntity>
}
