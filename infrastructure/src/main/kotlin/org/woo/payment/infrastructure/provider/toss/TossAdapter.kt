package org.woo.payment.infrastructure.provider.toss

import org.platformholder.payment.application.provider.ConfirmRequest
import org.platformholder.payment.application.provider.ConfirmResult
import org.platformholder.payment.application.provider.PaymentProvider
import org.platformholder.payment.application.provider.ProviderPayload
import org.platformholder.payment.application.provider.RefundRequest
import org.platformholder.payment.application.provider.RefundResult
import org.platformholder.payment.domain.provider.ProviderType
import org.springframework.stereotype.Component

/**
 * Toss Payments 어댑터 (Phase 1 skeleton).
 *
 * 실제 HTTP 호출은 Phase 1 구현 시 RestClient + secret key Basic Auth.
 * Phase 1 시 sandbox 환경(테스트 키)에서 통합 테스트.
 */
@Component
class TossAdapter : PaymentProvider {

    override val type: ProviderType = ProviderType.TOSS

    override fun confirm(request: ConfirmRequest): ConfirmResult {
        val payload = request.providerPayload
        require(payload is ProviderPayload.Toss) {
            "TossAdapter requires ProviderPayload.Toss, got ${payload::class.simpleName}"
        }
        // TODO Phase 1 구현:
        //   POST https://api.tosspayments.com/v1/payments/confirm
        //   Authorization: Basic base64(secret:)
        //   body: { paymentKey, orderId, amount }
        //   응답: status, totalAmount, approvedAt, method, ...
        //   amount 불일치 검증 + idempotency Toss 측 보장 (paymentKey 기반)
        TODO("Phase 1 구현 — Toss confirm API 호출")
    }

    override fun refund(request: RefundRequest): RefundResult {
        // TODO Phase 1 구현:
        //   POST https://api.tosspayments.com/v1/payments/{paymentKey}/cancel
        //   Idempotency-Key 헤더 필수
        //   body: { cancelReason, cancelAmount? }
        //   응답: cancels[].transactionKey 를 providerRefundId로 저장
        TODO("Phase 1 구현 — Toss cancel API 호출")
    }
}
