package org.woo.payment.infrastructure.persistence.transaction

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * §7.5 payment_transaction (append-only, P8).
 *
 * provider_payment_key는 각 거래의 고유 ID (Toss paymentKey / Apple transactionId / Google orderId).
 * 매 RENEWAL마다 새 값. 같은 구독+같은 주기 중복은 (subscription_id, period_end, type) unique로 차단.
 *
 * UPDATE/DELETE 금지 — Repository에서 save()만 사용.
 */
@Entity
@Table(name = "payment_transaction")
class PaymentTransactionEntity(
    @Id @Column(name = "id", length = 36)
    val id: String,

    @Column(name = "order_id", length = 36, nullable = false)
    val orderId: String,

    @Column(name = "subscription_id", length = 36)
    val subscriptionId: String? = null,

    @Column(name = "type", length = 30, nullable = false)
    val type: String, // AUTHORIZE / APPROVE / CANCEL / REFUND / RENEWAL / CHARGEBACK

    @Column(name = "status", length = 30, nullable = false)
    val status: String, // PENDING / SUCCEEDED / FAILED

    @Column(name = "provider", length = 30, nullable = false)
    val provider: String,

    @Column(name = "provider_payment_key", length = 200, nullable = false)
    val providerPaymentKey: String,

    @Column(name = "period_start")
    val periodStart: Instant? = null,

    @Column(name = "period_end")
    val periodEnd: Instant? = null,

    @Column(name = "amount", nullable = false)
    val amount: Long,

    @Column(name = "currency", length = 3, nullable = false)
    val currency: String,

    @Column(name = "raw_payload_json", columnDefinition = "json")
    val rawPayloadJson: String? = null,

    @Column(name = "processed_at")
    val processedAt: Instant? = null,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,
)
