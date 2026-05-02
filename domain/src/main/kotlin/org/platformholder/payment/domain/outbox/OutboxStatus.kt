package org.platformholder.payment.domain.outbox

enum class OutboxStatus {
    PENDING,    // 발행 대기 (재시도 포함)
    PUBLISHED,  // Kafka 발행 완료 (terminal)
}
