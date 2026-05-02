package org.platformholder.payment.domain.outbox

import java.time.Duration
import java.time.Instant

/**
 * P3 Outbox 이벤트 — DB 트랜잭션 안에서 다른 변경과 함께 insert.
 *
 * 별도 워커가 [isReadyToPublish] row를 SELECT 후 Kafka publish → [markPublished].
 * 실패 시 [markFailed]로 백오프 재시도. PUBLISHED는 terminal.
 */
data class OutboxEvent(
    val aggregateType: String,
    val aggregateId: String,
    val eventType: String,
    val payload: String,
    val status: OutboxStatus,
    val attempts: Int,
    val nextAttemptAt: Instant,
    val publishedAt: Instant?,
    val lastError: String? = null,
    val createdAt: Instant,
) {

    fun isReadyToPublish(at: Instant): Boolean =
        status == OutboxStatus.PENDING && nextAttemptAt <= at

    fun markPublished(at: Instant): OutboxEvent {
        check(status == OutboxStatus.PENDING) {
            "Cannot mark PUBLISHED from status=$status (terminal)"
        }
        return copy(
            status = OutboxStatus.PUBLISHED,
            publishedAt = at,
            attempts = attempts + 1,
            lastError = null,
        )
    }

    fun markFailed(at: Instant, error: String): OutboxEvent {
        check(status == OutboxStatus.PENDING) {
            "Cannot mark FAILED from status=$status (already published)"
        }
        val nextAttempts = attempts + 1
        val backoff = backoffFor(nextAttempts)
        return copy(
            attempts = nextAttempts,
            nextAttemptAt = at.plus(backoff),
            lastError = error,
        )
    }

    /** 임계 attempts 이상 누적되면 alert (운영 가시성). */
    fun shouldAlert(): Boolean = attempts >= ALERT_THRESHOLD

    companion object {
        private const val ALERT_THRESHOLD = 10

        // 지수 백오프 — 1s, 5s, 30s, 2m, 12m, 1h, 1h, 1h ...
        private val BACKOFF_SCHEDULE: List<Duration> = listOf(
            Duration.ofSeconds(1),
            Duration.ofSeconds(5),
            Duration.ofSeconds(30),
            Duration.ofMinutes(2),
            Duration.ofMinutes(12),
            Duration.ofHours(1),
        )

        private fun backoffFor(attempts: Int): Duration =
            BACKOFF_SCHEDULE.getOrElse(attempts - 1) { BACKOFF_SCHEDULE.last() }

        fun create(
            aggregateType: String,
            aggregateId: String,
            eventType: String,
            payload: String,
            now: Instant,
        ): OutboxEvent {
            require(aggregateType.isNotBlank()) { "aggregateType must not be blank" }
            require(aggregateId.isNotBlank()) { "aggregateId must not be blank" }
            require(eventType.isNotBlank()) { "eventType must not be blank" }
            require(payload.isNotBlank()) { "payload must not be blank" }
            return OutboxEvent(
                aggregateType = aggregateType,
                aggregateId = aggregateId,
                eventType = eventType,
                payload = payload,
                status = OutboxStatus.PENDING,
                attempts = 0,
                nextAttemptAt = now,
                publishedAt = null,
                createdAt = now,
            )
        }
    }
}
