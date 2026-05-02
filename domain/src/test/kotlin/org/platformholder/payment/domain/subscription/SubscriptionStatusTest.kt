package org.platformholder.payment.domain.subscription

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

/**
 * P6 Subscription 상태머신 (PRD §6.6.6 + §7.6).
 *
 * AWAITING_REVOKE는 R11에서 폐기됨 — top_up_block 흐름이 extend로 통일되면서 제거.
 */
class SubscriptionStatusTest : DescribeSpec({

    describe("Subscription 상태머신") {

        context("가입 흐름") {
            it("PENDING → AWAITING_CONFIRM (Toss 빌링)") {
                SubscriptionStatus.PENDING.canTransitionTo(SubscriptionStatus.AWAITING_CONFIRM) shouldBe true
            }
            it("PENDING → AWAITING_VERIFY (IAP)") {
                SubscriptionStatus.PENDING.canTransitionTo(SubscriptionStatus.AWAITING_VERIFY) shouldBe true
            }
            it("AWAITING_CONFIRM → ACTIVE") {
                SubscriptionStatus.AWAITING_CONFIRM.canTransitionTo(SubscriptionStatus.ACTIVE) shouldBe true
            }
            it("AWAITING_VERIFY → ACTIVE") {
                SubscriptionStatus.AWAITING_VERIFY.canTransitionTo(SubscriptionStatus.ACTIVE) shouldBe true
            }
        }

        context("자동 갱신 (Phase 2 SUBS)") {
            it("ACTIVE → AWAITING_RENEWAL (스케줄러 진입)") {
                SubscriptionStatus.ACTIVE.canTransitionTo(SubscriptionStatus.AWAITING_RENEWAL) shouldBe true
            }
            it("AWAITING_RENEWAL → ACTIVE (갱신 성공)") {
                SubscriptionStatus.AWAITING_RENEWAL.canTransitionTo(SubscriptionStatus.ACTIVE) shouldBe true
            }
            it("AWAITING_RENEWAL → PAST_DUE (갱신 실패)") {
                SubscriptionStatus.AWAITING_RENEWAL.canTransitionTo(SubscriptionStatus.PAST_DUE) shouldBe true
            }
            it("PAST_DUE → ACTIVE (재시도 성공)") {
                SubscriptionStatus.PAST_DUE.canTransitionTo(SubscriptionStatus.ACTIVE) shouldBe true
            }
            it("PAST_DUE → GRACE (재시도 모두 실패)") {
                SubscriptionStatus.PAST_DUE.canTransitionTo(SubscriptionStatus.GRACE) shouldBe true
            }
            it("GRACE → ACTIVE (유예기간 내 결제 성공)") {
                SubscriptionStatus.GRACE.canTransitionTo(SubscriptionStatus.ACTIVE) shouldBe true
            }
            it("GRACE → EXPIRED (유예 만료)") {
                SubscriptionStatus.GRACE.canTransitionTo(SubscriptionStatus.EXPIRED) shouldBe true
            }
        }

        context("취소·회수") {
            it("ACTIVE → CANCELED (사용자 해지 요청)") {
                SubscriptionStatus.ACTIVE.canTransitionTo(SubscriptionStatus.CANCELED) shouldBe true
            }
            it("CANCELED → EXPIRED (현재 기간 종료)") {
                SubscriptionStatus.CANCELED.canTransitionTo(SubscriptionStatus.EXPIRED) shouldBe true
            }
            it("ACTIVE → REVOKED (환불·차지백 즉시 회수)") {
                SubscriptionStatus.ACTIVE.canTransitionTo(SubscriptionStatus.REVOKED) shouldBe true
            }
        }

        context("terminal 상태") {
            it("EXPIRED는 어떤 전이도 불가") {
                SubscriptionStatus.values().forEach { target ->
                    SubscriptionStatus.EXPIRED.canTransitionTo(target) shouldBe false
                }
            }
            it("REVOKED는 어떤 전이도 불가") {
                SubscriptionStatus.values().forEach { target ->
                    SubscriptionStatus.REVOKED.canTransitionTo(target) shouldBe false
                }
            }
            it("FAILED는 어떤 전이도 불가") {
                SubscriptionStatus.values().forEach { target ->
                    SubscriptionStatus.FAILED.canTransitionTo(target) shouldBe false
                }
            }
        }

        context("R11에서 폐기된 AWAITING_REVOKE는 enum에 없음") {
            it("SubscriptionStatus enum에 AWAITING_REVOKE 값이 없다") {
                SubscriptionStatus.values()
                    .map { it.name }
                    .none { it == "AWAITING_REVOKE" } shouldBe true
            }
        }

        context("비합법 전이 차단") {
            it("PENDING → ACTIVE 직접 전이 금지") {
                SubscriptionStatus.PENDING.canTransitionTo(SubscriptionStatus.ACTIVE) shouldBe false
            }
            it("EXPIRED → ACTIVE 부활 금지") {
                SubscriptionStatus.EXPIRED.canTransitionTo(SubscriptionStatus.ACTIVE) shouldBe false
            }
            it("transitionTo는 비합법 전이 시 IllegalStateTransitionException") {
                shouldThrow<IllegalStateTransitionException> {
                    SubscriptionStatus.PENDING.transitionTo(SubscriptionStatus.ACTIVE)
                }
            }
        }
    }
})
