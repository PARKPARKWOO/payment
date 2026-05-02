package org.woo.payment.infrastructure.persistence.refund

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * §7.5b payment_refund — 환불/취소 ledger.
 *
 * 다층 unique (P2):
 *  - (provider, provider_refund_id) WHERE NOT NULL — Provider 응답 ID 중복
 *  - (order_id, idempotency_key) — 사용자/Admin 재시도 안전
 */
@Entity
@Table(name = "payment_refund")
class PaymentRefundEntity(
    @Id @Column(name = "id", length = 36)
    val id: String,

    @Column(name = "order_id", length = 36, nullable = false)
    val orderId: String,

    @Column(name = "subscription_id", length = 36)
    val subscriptionId: String? = null,

    @Column(name = "idempotency_key", length = 100, nullable = false)
    val idempotencyKey: String,

    @Column(name = "provider", length = 30, nullable = false)
    val provider: String,

    @Column(name = "provider_refund_id", length = 200)
    var providerRefundId: String? = null, // Google revoke는 empty body라 NULL 가능

    @Column(name = "refund_type", length = 30, nullable = false)
    val refundType: String, // FULL / PARTIAL / PRORATED / CHARGEBACK

    @Column(name = "status", length = 30, nullable = false)
    var status: String, // REQUESTED / PROCESSING / SUCCEEDED / FAILED / REJECTED

    @Column(name = "amount", nullable = false)
    val amount: Long,

    @Column(name = "currency", length = 3, nullable = false)
    val currency: String,

    @Column(name = "reason_code", length = 50, nullable = false)
    val reasonCode: String,

    @Column(name = "reason_detail", length = 500)
    val reasonDetail: String? = null,

    @Column(name = "revoke_mode", length = 30)
    val revokeMode: String? = null,

    @Column(name = "requested_by", length = 100)
    val requestedBy: String? = null,

    @Column(name = "approved_by", length = 100)
    var approvedBy: String? = null,

    @Column(name = "requested_at", nullable = false)
    val requestedAt: Instant,

    @Column(name = "processed_at")
    var processedAt: Instant? = null,

    @Column(name = "last_error", length = 500)
    var lastError: String? = null,

    @Column(name = "process_attempts", nullable = false)
    var processAttempts: Int = 0,

    @Column(name = "raw_payload_json", columnDefinition = "json")
    var rawPayloadJson: String? = null,
)
