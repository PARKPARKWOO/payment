package org.platformholder.payment.domain.audit

import java.time.Instant

/**
 * P8 payment_audit_log row (PRD §7.10).
 *
 * append-only — DB UPDATE/DELETE 금지. 1년 보존 후 cold storage 이동.
 * 토큰/secret은 caller가 마스킹 후 전달.
 */
data class AuditEntry(
    val aggregateType: String,
    val aggregateId: String,
    val action: String,
    val actorType: ActorType,
    val actorId: String? = null,
    val beforeJson: String? = null,
    val afterJson: String? = null,
    val metadataJson: String? = null,
    val occurredAt: Instant,
) {
    init {
        require(aggregateType.isNotBlank()) { "aggregateType must not be blank" }
        require(aggregateId.isNotBlank()) { "aggregateId must not be blank" }
        require(action.isNotBlank()) { "action must not be blank" }
        if (actorType.requiresActorId()) {
            require(!actorId.isNullOrBlank()) {
                "actorId required when actorType=$actorType"
            }
        }
    }
}
