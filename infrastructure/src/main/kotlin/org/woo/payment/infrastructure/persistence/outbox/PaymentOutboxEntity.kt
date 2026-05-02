package org.woo.payment.infrastructure.persistence.outbox

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.platformholder.payment.domain.outbox.OutboxStatus
import java.time.Instant

/**
 * §7.9 payment_outbox (★ P3).
 *
 * DB 트랜잭션 안에서 다른 변경(order/grant)과 함께 insert. 별도 워커가 status=PENDING +
 * next_attempt_at <= now()를 SELECT 후 Kafka publish → markPublished.
 *
 * 상태머신: 도메인 [OutboxEvent]가 invariant 보장. 본 entity는 매핑만.
 */
@Entity
@Table(name = "payment_outbox")
class PaymentOutboxEntity(
    @Id @Column(name = "id", length = 36)
    val id: String,

    @Column(name = "aggregate_type", length = 50, nullable = false)
    val aggregateType: String,

    @Column(name = "aggregate_id", length = 36, nullable = false)
    val aggregateId: String,

    @Column(name = "event_type", length = 100, nullable = false)
    val eventType: String,

    @Column(name = "payload_json", columnDefinition = "json", nullable = false)
    val payloadJson: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    var status: OutboxStatus = OutboxStatus.PENDING,

    @Column(name = "published_at")
    var publishedAt: Instant? = null,

    @Column(name = "attempts", nullable = false)
    var attempts: Int = 0,

    @Column(name = "next_attempt_at")
    var nextAttemptAt: Instant? = null,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,
)
