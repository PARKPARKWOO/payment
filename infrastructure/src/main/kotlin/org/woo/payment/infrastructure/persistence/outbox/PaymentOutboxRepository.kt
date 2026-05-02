package org.woo.payment.infrastructure.persistence.outbox

import org.platformholder.payment.domain.outbox.OutboxStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant

interface PaymentOutboxRepository : JpaRepository<PaymentOutboxEntity, String> {

    /** OutboxWorker 폴링 — PENDING + next_attempt_at 도달. */
    @Query(
        """
        SELECT o FROM PaymentOutboxEntity o
        WHERE o.status = :status
          AND (o.nextAttemptAt IS NULL OR o.nextAttemptAt <= :now)
        ORDER BY o.createdAt ASC
        """,
    )
    fun findReadyForPublish(
        @Param("status") status: OutboxStatus,
        @Param("now") now: Instant,
    ): List<PaymentOutboxEntity>

    fun findAllByAggregateTypeAndAggregateId(
        aggregateType: String,
        aggregateId: String,
    ): List<PaymentOutboxEntity>

    /** Alert detection — PUBLISHED 안 된 누적 row가 임계값 초과. */
    fun countByStatus(status: OutboxStatus): Long
}
