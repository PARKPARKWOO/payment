package org.woo.payment.infrastructure.provider.google

import org.platformholder.payment.application.provider.ConfirmRequest
import org.platformholder.payment.application.provider.ConfirmResult
import org.platformholder.payment.application.provider.PaymentProvider
import org.platformholder.payment.application.provider.ProviderPayload
import org.platformholder.payment.application.provider.RefundRequest
import org.platformholder.payment.application.provider.RefundResult
import org.platformholder.payment.domain.provider.ProviderType
import org.springframework.stereotype.Component

/**
 * Google Play Billing 어댑터 (Phase 1 skeleton).
 *
 * 검증 API 분기 (acknowledge_api_target 기준):
 *  - PRODUCTS (INAPP_NON_CONSUMABLE) → purchases.products.get
 *  - SUBSCRIPTIONS (SUBS / SUBS_PREPAID) → purchases.subscriptionsv2.get
 *
 * Acknowledge (Phase D, 서버 단독):
 *  - PRODUCTS → purchases.products.acknowledge
 *  - SUBSCRIPTIONS → purchases.subscriptions.acknowledge
 *
 * 환불:
 *  - SUBS 자동갱신: subscriptionsv2.revoke 능동 호출 가능
 *  - SUBS_PREPAID: prepaidSubscriptionNotSupported 에러 가능 — Play Console 또는
 *    orders.refund(orderId)로 fallback
 *  - INAPP: Play Console 환불 + RTDN 동기화
 */
@Component
class GooglePlayAdapter : PaymentProvider {

    override val type: ProviderType = ProviderType.GOOGLE_PLAY

    override fun confirm(request: ConfirmRequest): ConfirmResult {
        val payload = request.providerPayload
        require(payload is ProviderPayload.GooglePurchase) {
            "GooglePlayAdapter requires ProviderPayload.GooglePurchase"
        }
        // TODO Phase 1 구현:
        //   1. Service account JWT로 OAuth2 토큰 획득
        //   2. acknowledge_api_target 분기:
        //        PRODUCTS → purchases.products.get(packageName, productId, purchaseToken)
        //        SUBSCRIPTIONS → purchases.subscriptionsv2.get(packageName, token)
        //   3. packageName 매칭 (StoreSkuMap.bundle_id_or_package)
        //   4. obfuscatedAccountId == userId 매칭
        //   5. SUBS_PREPAID (§18.1): lineItems[].expiryTime을 source of truth로
        TODO("Phase 1 구현 — Google Play Developer API verify")
    }

    /**
     * Phase D — acknowledge 호출. acknowledgeProduct/acknowledgeSubscription 분기는
     * payment_order.acknowledge_api_target 기준으로 caller(`AcknowledgeRetryWorker`)가 결정.
     */
    fun acknowledgeProduct(packageName: String, productId: String, purchaseToken: String) {
        // TODO purchases.products.acknowledge
    }

    fun acknowledgeSubscription(packageName: String, subscriptionId: String, purchaseToken: String) {
        // TODO purchases.subscriptions.acknowledge
    }

    override fun refund(request: RefundRequest): RefundResult {
        // §18.4 Phase 1 known issue: SUBS_PREPAID는 subscriptionsv2.revoke가 안 될 수 있음.
        // 호출 후 prepaidSubscriptionNotSupported 응답이면 caller가 manual queue로 fallback.
        // SUBS 자동갱신은 정상 동작 기대.
        TODO("Phase 1 구현 — subscriptionsv2.revoke (또는 orders.refund fallback)")
    }
}
