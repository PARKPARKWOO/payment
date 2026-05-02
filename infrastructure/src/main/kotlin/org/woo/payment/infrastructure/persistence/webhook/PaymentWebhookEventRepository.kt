package org.woo.payment.infrastructure.persistence.webhook

import org.springframework.data.jpa.repository.JpaRepository

interface PaymentWebhookEventRepository : JpaRepository<PaymentWebhookEventEntity, String> {

    /** P2 replay attack 차단 — (provider, event_id)는 unique. */
    fun findByProviderAndProviderEventId(
        provider: String,
        providerEventId: String,
    ): PaymentWebhookEventEntity?

    /** 미처리 이벤트 (워커 재처리 큐). */
    fun findAllByProcessedFalseOrderByReceivedAtAsc(): List<PaymentWebhookEventEntity>
}
