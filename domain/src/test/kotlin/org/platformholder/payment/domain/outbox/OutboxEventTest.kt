package org.platformholder.payment.domain.outbox

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.Duration
import java.time.Instant

/**
 * P3 Outbox 패턴 도메인 (PRD §7.9).
 *
 * 단일 DB 트랜잭션 안에서 (order/grant 변경 + Outbox row insert) 함께 커밋. 별도 워커가 PENDING row를
 * Kafka로 publish — at-least-once. 컨슈머 멱등 처리.
 */
class OutboxEventTest : DescribeSpec({

    val now: Instant = Instant.parse("2026-05-02T00:00:00Z")

    describe("OutboxEvent 도메인") {

        context("PENDING 상태로 생성") {
            it("신규 이벤트는 PENDING + attempts=0 + next_attempt_at=즉시(now)") {
                val event = OutboxEvent.create(
                    aggregateType = "ORDER",
                    aggregateId = "order-uuid",
                    eventType = "ORDER_PAID",
                    payload = """{"orderId":"order-uuid"}""",
                    now = now,
                )

                event.status shouldBe OutboxStatus.PENDING
                event.attempts shouldBe 0
                event.nextAttemptAt shouldBe now
                event.publishedAt shouldBe null
            }

            it("aggregateType은 비어있으면 IllegalArgumentException") {
                shouldThrow<IllegalArgumentException> {
                    OutboxEvent.create(
                        aggregateType = "",
                        aggregateId = "x",
                        eventType = "Y",
                        payload = "{}",
                        now = now,
                    )
                }
            }

            it("payload가 비어있으면 IllegalArgumentException (이벤트 컨슈머 정합성)") {
                shouldThrow<IllegalArgumentException> {
                    OutboxEvent.create(
                        aggregateType = "ORDER",
                        aggregateId = "order-uuid",
                        eventType = "Y",
                        payload = "",
                        now = now,
                    )
                }
            }
        }

        context("publish 성공 전이") {
            it("PENDING → PUBLISHED + publishedAt set + attempts++") {
                val event = OutboxEvent.create("ORDER", "x", "Y", "{}", now)

                val published = event.markPublished(now.plusSeconds(2))

                published.status shouldBe OutboxStatus.PUBLISHED
                published.publishedAt shouldBe now.plusSeconds(2)
                published.attempts shouldBe 1
            }

            it("PUBLISHED 상태에서 다시 markPublished는 IllegalStateException (terminal)") {
                val event = OutboxEvent.create("ORDER", "x", "Y", "{}", now)
                    .markPublished(now)

                shouldThrow<IllegalStateException> {
                    event.markPublished(now.plusSeconds(1))
                }
            }
        }

        context("publish 실패 전이 + 백오프") {
            it("PENDING → PENDING (재시도) — attempts++, next_attempt_at = now + backoff") {
                val event = OutboxEvent.create("ORDER", "x", "Y", "{}", now)

                val retried = event.markFailed(now, error = "Kafka unreachable")

                retried.status shouldBe OutboxStatus.PENDING
                retried.attempts shouldBe 1
                // 1차 실패 후 백오프: 1초 (최소)
                retried.nextAttemptAt shouldBe now.plus(Duration.ofSeconds(1))
            }

            it("백오프는 지수 증가 (1s, 5s, 30s, 2m, 12m, 1h)") {
                var event = OutboxEvent.create("ORDER", "x", "Y", "{}", now)

                event = event.markFailed(now, "fail")
                event.nextAttemptAt shouldBe now.plus(Duration.ofSeconds(1))

                event = event.markFailed(now, "fail")
                event.nextAttemptAt shouldBe now.plus(Duration.ofSeconds(5))

                event = event.markFailed(now, "fail")
                event.nextAttemptAt shouldBe now.plus(Duration.ofSeconds(30))

                event = event.markFailed(now, "fail")
                event.nextAttemptAt shouldBe now.plus(Duration.ofMinutes(2))

                event = event.markFailed(now, "fail")
                event.nextAttemptAt shouldBe now.plus(Duration.ofMinutes(12))

                event = event.markFailed(now, "fail")
                event.nextAttemptAt shouldBe now.plus(Duration.ofHours(1))

                // 7회 이상은 최대값 (1h) 유지
                event = event.markFailed(now, "fail")
                event.nextAttemptAt shouldBe now.plus(Duration.ofHours(1))
                event.attempts shouldBe 7
            }

            it("실패 횟수가 임계값(10) 이상이면 alert 대상으로 식별") {
                var event = OutboxEvent.create("ORDER", "x", "Y", "{}", now)
                repeat(10) { event = event.markFailed(now, "fail") }

                event.attempts shouldBe 10
                event.shouldAlert() shouldBe true
            }

            it("PUBLISHED 상태에서 markFailed는 IllegalStateException (이미 성공)") {
                val event = OutboxEvent.create("ORDER", "x", "Y", "{}", now)
                    .markPublished(now)

                shouldThrow<IllegalStateException> {
                    event.markFailed(now, "ignored")
                }
            }
        }

        context("워커 SELECT 조건 helper") {
            it("nextAttemptAt <= now 이면 처리 가능") {
                val event = OutboxEvent.create("ORDER", "x", "Y", "{}", now)
                event.isReadyToPublish(now) shouldBe true
                event.isReadyToPublish(now.plusSeconds(1)) shouldBe true
            }

            it("nextAttemptAt 가 미래면 대기") {
                val event = OutboxEvent.create("ORDER", "x", "Y", "{}", now)
                    .markFailed(now, "fail") // next_attempt_at = now + 1s

                event.isReadyToPublish(now) shouldBe false
                event.isReadyToPublish(now.plus(Duration.ofMillis(500))) shouldBe false
                event.isReadyToPublish(now.plus(Duration.ofSeconds(1))) shouldBe true
            }

            it("PUBLISHED는 readyToPublish=false (이미 처리됨)") {
                val event = OutboxEvent.create("ORDER", "x", "Y", "{}", now)
                    .markPublished(now)

                event.isReadyToPublish(now.plusSeconds(100)) shouldBe false
            }
        }
    }
})
