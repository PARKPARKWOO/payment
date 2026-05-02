package org.platformholder.payment.application.provider

import org.platformholder.payment.domain.money.Money
import org.platformholder.payment.domain.provider.ProviderType
import java.time.Instant

/**
 * Provider 통합 포트 (hexagonal architecture).
 *
 * 어댑터 (TossAdapter / AppleIAPAdapter / GooglePlayAdapter)가 구현. 모든 Provider 호출은 본 인터페이스를
 * 통해서만 — 외부 호출은 §2.5 P3에 따라 항상 트랜잭션 밖에서 수행.
 */
interface PaymentProvider {

    val type: ProviderType

    /**
     * 결제 승인 (Toss confirm 또는 IAP receipt verify).
     */
    fun confirm(request: ConfirmRequest): ConfirmResult

    /**
     * 환불 / 취소 (Toss `cancel` API 또는 Google `subscriptionsv2.revoke` 등).
     * Apple은 환불 API가 없어 [UnsupportedOperationException]을 던질 수 있다.
     */
    fun refund(request: RefundRequest): RefundResult
}

data class ConfirmRequest(
    val orderId: String,
    val expectedAmount: Money,
    val providerPayload: ProviderPayload,
)

/**
 * Provider별 검증 페이로드. Toss는 paymentKey, Apple은 jwsTransaction, Google은 purchaseToken.
 */
sealed class ProviderPayload {
    data class Toss(val paymentKey: String, val providerOrderId: String) : ProviderPayload()
    data class AppleJws(val jwsTransaction: String, val appAccountToken: String?) : ProviderPayload()
    data class GooglePurchase(
        val purchaseToken: String,
        val productSku: String,
        val obfuscatedAccountId: String?,
    ) : ProviderPayload()
}

data class ConfirmResult(
    val providerPaymentKey: String,    // Toss paymentKey / Apple transactionId / Google orderId
    val approvedAmount: Money,
    val approvedAt: Instant,
    val periodStart: Instant? = null,  // 구독 결제만
    val periodEnd: Instant? = null,
    val rawPayloadJson: String,        // 마스킹 후 원본 (감사용)
)

data class RefundRequest(
    val providerPaymentKey: String,
    val refundAmount: Money,
    val reason: String,
)

data class RefundResult(
    val providerRefundId: String?,     // Google revoke는 empty body라 NULL 가능
    val refundedAmount: Money,
    val refundedAt: Instant,
    val rawPayloadJson: String,
)
