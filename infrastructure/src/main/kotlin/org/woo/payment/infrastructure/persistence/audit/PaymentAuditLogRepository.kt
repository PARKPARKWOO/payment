package org.woo.payment.infrastructure.persistence.audit

import org.platformholder.payment.domain.audit.ActorType
import org.springframework.data.jpa.repository.JpaRepository

/**
 * append-only — DELETE/수정 메서드 제공 안 함.
 */
interface PaymentAuditLogRepository : JpaRepository<PaymentAuditLogEntity, String> {

    fun findAllByAggregateTypeAndAggregateIdOrderByOccurredAtAsc(
        aggregateType: String,
        aggregateId: String,
    ): List<PaymentAuditLogEntity>

    fun findAllByActorTypeAndActorIdOrderByOccurredAtDesc(
        actorType: ActorType,
        actorId: String,
    ): List<PaymentAuditLogEntity>
}
