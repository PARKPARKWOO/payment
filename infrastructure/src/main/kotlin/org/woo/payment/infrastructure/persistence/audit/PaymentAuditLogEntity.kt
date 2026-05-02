package org.woo.payment.infrastructure.persistence.audit

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.platformholder.payment.domain.audit.ActorType
import java.time.Instant

/**
 * §7.10 payment_audit_log (★ P8 append-only).
 *
 * 모든 상태 변경 기록. UPDATE/DELETE 금지. 1년 보존 후 cold storage.
 */
@Entity
@Table(name = "payment_audit_log")
class PaymentAuditLogEntity(
    @Id @Column(name = "id", length = 36)
    val id: String,

    @Column(name = "aggregate_type", length = 50, nullable = false)
    val aggregateType: String,
    // ORDER / SUBSCRIPTION / ENTITLEMENT_GRANT / WEBHOOK / REFUND

    @Column(name = "aggregate_id", length = 36, nullable = false)
    val aggregateId: String,

    @Column(name = "action", length = 100, nullable = false)
    val action: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_type", length = 20, nullable = false)
    val actorType: ActorType,

    @Column(name = "actor_id", length = 100)
    val actorId: String? = null,

    @Column(name = "before_json", columnDefinition = "json")
    val beforeJson: String? = null,

    @Column(name = "after_json", columnDefinition = "json")
    val afterJson: String? = null,

    @Column(name = "metadata_json", columnDefinition = "json")
    val metadataJson: String? = null,

    @Column(name = "occurred_at", nullable = false)
    val occurredAt: Instant,
)
