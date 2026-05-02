package org.woo.payment.infrastructure.provider.apple

import org.platformholder.payment.application.provider.ConfirmRequest
import org.platformholder.payment.application.provider.ConfirmResult
import org.platformholder.payment.application.provider.PaymentProvider
import org.platformholder.payment.application.provider.ProviderPayload
import org.platformholder.payment.application.provider.RefundRequest
import org.platformholder.payment.application.provider.RefundResult
import org.platformholder.payment.domain.provider.ProviderType
import org.springframework.stereotype.Component

/**
 * Apple IAP 어댑터 (Phase 1 skeleton).
 *
 * StoreKit 2 jwsTransaction 검증 + bundle_id / appAccountToken 매칭.
 * App Store Server API:
 *  - GET /inApps/v1/transactions/{transactionId} (단건 검증)
 *  - GET /inApps/v1/history/{originalTransactionId} (NRS reconciler용)
 *  - GET /inApps/v1/subscriptions/{originalTransactionId} (자동갱신 전용 — NRS에 사용 금지)
 */
@Component
class AppleIAPAdapter : PaymentProvider {

    override val type: ProviderType = ProviderType.APPLE_IAP

    override fun confirm(request: ConfirmRequest): ConfirmResult {
        val payload = request.providerPayload
        require(payload is ProviderPayload.AppleJws) {
            "AppleIAPAdapter requires ProviderPayload.AppleJws"
        }
        // TODO Phase 1 구현:
        //   1. JWS payload 디코드 + Apple 공개키로 서명 검증
        //   2. bundle_id 매칭 (StoreSkuMap.bundle_id_or_package vs jws.bundleId)
        //   3. appAccountToken == userId 매칭 (RECEIPT_USER_MISMATCH 차단)
        //   4. transactionId, originalTransactionId, purchaseDate, expiresDate 추출
        TODO("Phase 1 구현 — JWS 검증")
    }

    override fun refund(request: RefundRequest): RefundResult {
        // Apple은 환불 API가 없다 — Apple 사용자가 직접 환불 요청, S2N V2로 결과 알림.
        // 우리는 환불 안내 deep link만 제공 (https://reportaproblem.apple.com/).
        throw UnsupportedOperationException(
            "Apple IAP does not provide a server-side refund API. " +
                "Direct user to https://reportaproblem.apple.com/ — REFUND notification will arrive via S2N V2.",
        )
    }
}
