package org.platformholder.payment.domain.subscription

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.Duration
import java.time.Instant

/**
 * Apple NRS / Google SUBS_PREPAID 활성 중 재구매 시 잔여 기간 누적 계산 (PRD §6.3 Phase C, R10/R11).
 *
 * 규칙: newExpiresAt = (active 있고 만료 전이면) active.expires_at + duration
 *                    (else)                       purchaseDate + duration
 *
 * Apple NRS는 자체 계산이 표준 (Apple expiryTime 응답 없음).
 * Google SUBS_PREPAID는 §18.1 Phase 1 known issues — Google 응답이 source of truth, 본 계산은 sanity check.
 */
class NrsExtendCalculatorTest : DescribeSpec({

    val now: Instant = Instant.parse("2026-04-29T00:00:00Z")
    val oneYear = Duration.ofDays(365)

    describe("Apple NRS extend 잔여 기간 누적") {

        context("active subscription 보유 중 재구매 = 잔여 기간 + duration") {
            it("만료 6개월 전 재구매 1년 = 결제일 + 1년 6개월") {
                val activeExpiresAt = now.plus(Duration.ofDays(180)) // 6개월 후 만료

                val newExpiresAt = NrsExtendCalculator.calculate(
                    activeExpiresAt = activeExpiresAt,
                    purchaseDate = now,
                    duration = oneYear,
                )

                // 기대: now + 180d + 365d = now + 545d
                newExpiresAt shouldBe now.plus(Duration.ofDays(545))
            }

            it("만료 30일 전 재구매 1년 = 결제일 + 13개월") {
                val activeExpiresAt = now.plus(Duration.ofDays(30))

                val newExpiresAt = NrsExtendCalculator.calculate(
                    activeExpiresAt = activeExpiresAt,
                    purchaseDate = now,
                    duration = oneYear,
                )

                newExpiresAt shouldBe now.plus(Duration.ofDays(395))
            }
        }

        context("만료 후 재구매 = 결제일 + duration") {
            it("active 없으면 결제일 + 1년") {
                val newExpiresAt = NrsExtendCalculator.calculate(
                    activeExpiresAt = null,
                    purchaseDate = now,
                    duration = oneYear,
                )

                newExpiresAt shouldBe now.plus(oneYear)
            }

            it("active 있지만 이미 만료(expires_at <= now)면 결제일 + 1년") {
                val expiredAt = now.minus(Duration.ofDays(10)) // 10일 전 이미 만료

                val newExpiresAt = NrsExtendCalculator.calculate(
                    activeExpiresAt = expiredAt,
                    purchaseDate = now,
                    duration = oneYear,
                )

                newExpiresAt shouldBe now.plus(oneYear)
            }

            it("active expires_at == now 경계는 만료로 간주 → 결제일 + 1년") {
                val newExpiresAt = NrsExtendCalculator.calculate(
                    activeExpiresAt = now, // 정확히 now에 만료
                    purchaseDate = now,
                    duration = oneYear,
                )

                newExpiresAt shouldBe now.plus(oneYear)
            }
        }

        context("사용자 결제 100% 보장 invariant") {
            it("결과 expires_at은 항상 purchaseDate + duration 이상이어야 한다") {
                // 어떤 active expires_at이 와도 사용자가 결제한 duration 이상은 받아야 함
                val cases = listOf(
                    null,
                    now.minus(Duration.ofDays(100)), // 이미 만료
                    now.plus(Duration.ofDays(1)),    // 1일 남음
                    now.plus(Duration.ofDays(180)),  // 6개월 남음
                )

                cases.forEach { active ->
                    val result = NrsExtendCalculator.calculate(
                        activeExpiresAt = active,
                        purchaseDate = now,
                        duration = oneYear,
                    )
                    val minExpected = now.plus(oneYear)
                    (result >= minExpected) shouldBe true
                }
            }
        }

        context("음수 duration 차단") {
            it("duration이 음수면 IllegalArgumentException") {
                io.kotest.assertions.throwables.shouldThrow<IllegalArgumentException> {
                    NrsExtendCalculator.calculate(
                        activeExpiresAt = null,
                        purchaseDate = now,
                        duration = Duration.ofDays(-30),
                    )
                }
            }

            it("duration이 0이면 IllegalArgumentException (의미 없는 결제)") {
                io.kotest.assertions.throwables.shouldThrow<IllegalArgumentException> {
                    NrsExtendCalculator.calculate(
                        activeExpiresAt = null,
                        purchaseDate = now,
                        duration = Duration.ZERO,
                    )
                }
            }
        }
    }
})
