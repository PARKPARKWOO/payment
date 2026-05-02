package org.platformholder.payment.domain.audit

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.Instant

/**
 * P8 Audit & Immutability — payment_audit_log append-only.
 *
 * 모든 상태 변경은 actor + before/after 스냅샷을 기록한다. 토큰/secret은 마스킹.
 */
class AuditEntryTest : DescribeSpec({

    val now: Instant = Instant.parse("2026-05-02T00:00:00Z")

    describe("AuditEntry 도메인") {

        context("필수 필드") {
            it("aggregateType + aggregateId + action + actorType은 필수") {
                val entry = AuditEntry(
                    aggregateType = "ORDER",
                    aggregateId = "order-uuid",
                    action = "ORDER_PAID",
                    actorType = ActorType.USER,
                    actorId = "user-123",
                    occurredAt = now,
                )

                entry.aggregateType shouldBe "ORDER"
                entry.action shouldBe "ORDER_PAID"
            }

            it("aggregateType 빈 값 차단") {
                shouldThrow<IllegalArgumentException> {
                    AuditEntry(
                        aggregateType = "",
                        aggregateId = "x",
                        action = "Y",
                        actorType = ActorType.SYSTEM,
                        occurredAt = now,
                    )
                }
            }
            it("action 빈 값 차단") {
                shouldThrow<IllegalArgumentException> {
                    AuditEntry(
                        aggregateType = "ORDER",
                        aggregateId = "x",
                        action = "",
                        actorType = ActorType.SYSTEM,
                        occurredAt = now,
                    )
                }
            }
        }

        context("ActorType 별 actor_id 정책") {
            it("USER / ADMIN은 actor_id 필수") {
                shouldThrow<IllegalArgumentException> {
                    AuditEntry(
                        aggregateType = "ORDER",
                        aggregateId = "x",
                        action = "PAID",
                        actorType = ActorType.USER,
                        actorId = null,
                        occurredAt = now,
                    )
                }
                shouldThrow<IllegalArgumentException> {
                    AuditEntry(
                        aggregateType = "ORDER",
                        aggregateId = "x",
                        action = "REFUND",
                        actorType = ActorType.ADMIN,
                        actorId = null,
                        occurredAt = now,
                    )
                }
            }
            it("SYSTEM / WEBHOOK / RECONCILER는 actor_id null 허용") {
                AuditEntry(
                    aggregateType = "ORDER",
                    aggregateId = "x",
                    action = "RECONCILED",
                    actorType = ActorType.RECONCILER,
                    actorId = null,
                    occurredAt = now,
                ).actorId shouldBe null
            }
        }

        context("snapshot before/after") {
            it("CREATED 액션은 before=null + after 필수") {
                val entry = AuditEntry(
                    aggregateType = "ORDER",
                    aggregateId = "order-uuid",
                    action = "CREATED",
                    actorType = ActorType.USER,
                    actorId = "user-123",
                    beforeJson = null,
                    afterJson = """{"status":"PENDING"}""",
                    occurredAt = now,
                )
                entry.beforeJson shouldBe null
                entry.afterJson shouldBe """{"status":"PENDING"}"""
            }

            it("STATUS_CHANGED 액션은 before+after 둘 다 필수 (의미)") {
                AuditEntry(
                    aggregateType = "ORDER",
                    aggregateId = "x",
                    action = "STATUS_CHANGED",
                    actorType = ActorType.USER,
                    actorId = "u",
                    beforeJson = """{"status":"PENDING"}""",
                    afterJson = """{"status":"PAID"}""",
                    occurredAt = now,
                )
            }
        }

        context("metadata") {
            it("metadata_json은 옵셔널 — 환불 사유, IP, refund_id 등") {
                val entry = AuditEntry(
                    aggregateType = "ORDER",
                    aggregateId = "order-uuid",
                    action = "REFUND_REQUESTED",
                    actorType = ActorType.USER,
                    actorId = "user-123",
                    metadataJson = """{"reason":"USER_REQUEST","ip":"1.2.3.4"}""",
                    occurredAt = now,
                )
                entry.metadataJson shouldBe """{"reason":"USER_REQUEST","ip":"1.2.3.4"}"""
            }
        }
    }
})
