package org.woo.payment.infrastructure.persistence.webhook

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * §7.8 payment_webhook_event — Toss webhook / Apple S2N V2 / Google RTDN 수신 기록.
 *
 * (provider, provider_event_id) unique로 replay attack 차단 (P2).
 */
@Entity
@Table(name = "payment_webhook_event")
class PaymentWebhookEventEntity(
    @Id @Column(name = "id", length = 36)
    val id: String,

    @Column(name = "provider", length = 30, nullable = false)
    val provider: String,

    @Column(name = "provider_event_id", length = 200, nullable = false)
    val providerEventId: String,
    // Toss eventId / Apple notificationUUID / Google Pub/Sub messageId

    @Column(name = "event_type", length = 100, nullable = false)
    val eventType: String,

    @Column(name = "signature_valid", nullable = false)
    var signatureValid: Boolean,

    @Column(name = "processed", nullable = false)
    var processed: Boolean = false,

    @Column(name = "process_attempts", nullable = false)
    var processAttempts: Int = 0,

    @Column(name = "last_error", length = 500)
    var lastError: String? = null,

    @Column(name = "raw_payload_json", columnDefinition = "json", nullable = false)
    val rawPayloadJson: String, // 마스킹 후 저장 (P12)

    @Column(name = "received_at", nullable = false)
    val receivedAt: Instant,

    @Column(name = "processed_at")
    var processedAt: Instant? = null,
)
