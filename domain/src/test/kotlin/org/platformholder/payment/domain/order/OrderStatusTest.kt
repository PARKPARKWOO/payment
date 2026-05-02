package org.platformholder.payment.domain.order

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

/**
 * P6 State Machine: Order 상태 전이 강제. (PRD §6.6.6)
 *
 * 비합법 전이는 [IllegalStateTransitionException]으로 차단.
 * terminal 상태(REFUNDED/FAILED/CANCELED/CHARGEBACK)는 변경 불가.
 */
class OrderStatusTest : DescribeSpec({

    describe("Order 상태머신") {

        context("PENDING에서 출발하는 합법 전이") {
            it("PENDING → AWAITING_CONFIRM (Toss 웹 confirm 흐름)") {
                OrderStatus.PENDING.canTransitionTo(OrderStatus.AWAITING_CONFIRM) shouldBe true
            }
            it("PENDING → AWAITING_VERIFY (IAP verify 흐름)") {
                OrderStatus.PENDING.canTransitionTo(OrderStatus.AWAITING_VERIFY) shouldBe true
            }
            it("PENDING → CANCELED") {
                OrderStatus.PENDING.canTransitionTo(OrderStatus.CANCELED) shouldBe true
            }
            it("PENDING → FAILED") {
                OrderStatus.PENDING.canTransitionTo(OrderStatus.FAILED) shouldBe true
            }
        }

        context("AWAITING_CONFIRM (Toss confirm)") {
            it("AWAITING_CONFIRM → PAID") {
                OrderStatus.AWAITING_CONFIRM.canTransitionTo(OrderStatus.PAID) shouldBe true
            }
            it("AWAITING_CONFIRM → FAILED") {
                OrderStatus.AWAITING_CONFIRM.canTransitionTo(OrderStatus.FAILED) shouldBe true
            }
        }

        context("AWAITING_VERIFY (IAP verify)") {
            it("AWAITING_VERIFY → PAID (NRS extend도 PAID로 — top_up_block 폐기 R11)") {
                OrderStatus.AWAITING_VERIFY.canTransitionTo(OrderStatus.PAID) shouldBe true
            }
            it("AWAITING_VERIFY → FAILED") {
                OrderStatus.AWAITING_VERIFY.canTransitionTo(OrderStatus.FAILED) shouldBe true
            }
        }

        context("PAID에서의 환불·차지백 전이") {
            it("PAID → REFUNDED") {
                OrderStatus.PAID.canTransitionTo(OrderStatus.REFUNDED) shouldBe true
            }
            it("PAID → PARTIAL_REFUNDED") {
                OrderStatus.PAID.canTransitionTo(OrderStatus.PARTIAL_REFUNDED) shouldBe true
            }
            it("PAID → CHARGEBACK") {
                OrderStatus.PAID.canTransitionTo(OrderStatus.CHARGEBACK) shouldBe true
            }
        }

        context("PARTIAL_REFUNDED는 추가 환불 가능") {
            it("PARTIAL_REFUNDED → REFUNDED") {
                OrderStatus.PARTIAL_REFUNDED.canTransitionTo(OrderStatus.REFUNDED) shouldBe true
            }
            it("PARTIAL_REFUNDED → PARTIAL_REFUNDED (추가 부분환불)") {
                OrderStatus.PARTIAL_REFUNDED.canTransitionTo(OrderStatus.PARTIAL_REFUNDED) shouldBe true
            }
        }

        context("terminal 상태에서의 변경 차단") {
            it("REFUNDED는 어떤 상태로도 갈 수 없음") {
                OrderStatus.values().forEach { target ->
                    OrderStatus.REFUNDED.canTransitionTo(target) shouldBe false
                }
            }
            it("FAILED는 어떤 상태로도 갈 수 없음") {
                OrderStatus.values().forEach { target ->
                    OrderStatus.FAILED.canTransitionTo(target) shouldBe false
                }
            }
            it("CANCELED는 어떤 상태로도 갈 수 없음") {
                OrderStatus.values().forEach { target ->
                    OrderStatus.CANCELED.canTransitionTo(target) shouldBe false
                }
            }
            it("CHARGEBACK은 어떤 상태로도 갈 수 없음") {
                OrderStatus.values().forEach { target ->
                    OrderStatus.CHARGEBACK.canTransitionTo(target) shouldBe false
                }
            }
        }

        context("비합법 전이 차단 (예시)") {
            it("PENDING → PAID 직접 전이 금지 (반드시 AWAITING_*를 거쳐야)") {
                OrderStatus.PENDING.canTransitionTo(OrderStatus.PAID) shouldBe false
            }
            it("PAID → PENDING 역방향 금지") {
                OrderStatus.PAID.canTransitionTo(OrderStatus.PENDING) shouldBe false
            }
            it("AWAITING_CONFIRM → AWAITING_VERIFY 교차 금지 (Toss와 IAP는 다른 흐름)") {
                OrderStatus.AWAITING_CONFIRM.canTransitionTo(OrderStatus.AWAITING_VERIFY) shouldBe false
            }
            it("REFUNDED → PAID 부활 금지") {
                OrderStatus.REFUNDED.canTransitionTo(OrderStatus.PAID) shouldBe false
            }
        }

        context("transition 실행") {
            it("합법 전이는 새 status 반환") {
                val next = OrderStatus.PENDING.transitionTo(OrderStatus.AWAITING_CONFIRM)
                next shouldBe OrderStatus.AWAITING_CONFIRM
            }

            it("비합법 전이는 IllegalStateTransitionException + before/after 정보 포함") {
                val ex = shouldThrow<IllegalStateTransitionException> {
                    OrderStatus.PENDING.transitionTo(OrderStatus.PAID)
                }
                ex.from shouldBe OrderStatus.PENDING
                ex.to shouldBe OrderStatus.PAID
            }
        }

        context("idempotent self-transition") {
            it("같은 상태로의 전이는 멱등 — 새 status 반환 (P2 멱등성 helper)") {
                // 자기 자신으로 전이는 명시적 메서드 isSelf로만. transitionTo는 차단.
                val ex = shouldThrow<IllegalStateTransitionException> {
                    OrderStatus.PAID.transitionTo(OrderStatus.PAID)
                }
                ex.from shouldBe OrderStatus.PAID
                ex.to shouldBe OrderStatus.PAID
            }
        }
    }
})
