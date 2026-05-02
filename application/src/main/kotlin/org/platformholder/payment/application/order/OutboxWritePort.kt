package org.platformholder.payment.application.order

import java.time.Instant

/**
 * Phase C에서 outbox row insert (P3). 단일 DB 트랜잭션 안에서 order/grant/outbox가 함께 commit.
 */
interface OutboxWritePort {
    fun insert(event: NewOutboxEvent)
}

data class NewOutboxEvent(
    val id: String,
    val aggregateType: String,
    val aggregateId: String,
    val eventType: String,
    val payloadJson: String,
    val createdAt: Instant,
)
