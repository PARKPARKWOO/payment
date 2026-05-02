package org.platformholder.payment.domain.entitlement

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import java.time.Instant

/**
 * §4.3 Entitlement 권한 판정 규칙 (PRD).
 *
 * active = 다음을 모두 만족:
 *  1. revoked_at IS NULL
 *  2. starts_at <= now
 *  3. expires_at IS NULL OR expires_at > now
 *
 * 다중 source는 OR 규칙 — 하나라도 active면 권한 있음.
 * (applicationId, userId, entitlementCode) 단위로 독립 — 다른 앱은 영향 없음.
 */
class EntitlementGrantTest : DescribeSpec({

    val now: Instant = Instant.parse("2026-04-29T00:00:00Z")
    val past: Instant = now.minusSeconds(86400)
    val future: Instant = now.plusSeconds(86400)

    describe("EntitlementGrant active 판정") {

        context("기본 invariants") {
            it("revoked_at NULL + starts_at 과거 + expires_at 미래 = active") {
                val g = grant(starts = past, expires = future, revoked = null)
                g.isActiveAt(now) shouldBe true
            }

            it("revoked_at SET = inactive (회수됨)") {
                val g = grant(starts = past, expires = future, revoked = past)
                g.isActiveAt(now) shouldBe false
            }

            it("starts_at 미래 = inactive (아직 시작 안 됨)") {
                val g = grant(starts = future, expires = future.plusSeconds(86400))
                g.isActiveAt(now) shouldBe false
            }

            it("expires_at 과거 = inactive (만료됨)") {
                val g = grant(starts = past, expires = past)
                g.isActiveAt(now) shouldBe false
            }

            it("expires_at NULL = 영구 (NON_CONSUMABLE)") {
                val g = grant(starts = past, expires = null)
                g.isActiveAt(now) shouldBe true
            }
        }

        context("경계 값") {
            it("starts_at == now = active (이미 시작)") {
                val g = grant(starts = now, expires = future)
                g.isActiveAt(now) shouldBe true
            }

            it("expires_at == now = inactive (정확히 만료 시각)") {
                // expires_at > now 규칙이므로 == now는 만료된 것으로 간주
                val g = grant(starts = past, expires = now)
                g.isActiveAt(now) shouldBe false
            }
        }
    }

    describe("EntitlementSet 권한 판정 (다중 source OR)") {

        context("같은 entitlement_code의 여러 grant 중 하나라도 active면 active") {
            it("BBR_REMOVE_ADS_LIFETIME(영구) + BBR_PLUS_MONTHLY(만료) → REMOVE_ADS active") {
                val grants = listOf(
                    grant(code = "REMOVE_ADS", starts = past, expires = null), // 영구
                    grant(code = "REMOVE_ADS", starts = past, expires = past), // 만료
                )
                val set = EntitlementSet(grants)

                set.has("REMOVE_ADS", at = now) shouldBe true
            }

            it("모두 만료 = inactive") {
                val grants = listOf(
                    grant(code = "REMOVE_ADS", starts = past, expires = past),
                    grant(code = "REMOVE_ADS", starts = past, expires = past),
                )
                val set = EntitlementSet(grants)

                set.has("REMOVE_ADS", at = now) shouldBe false
            }

            it("하나는 active, 하나는 revoked → active") {
                val grants = listOf(
                    grant(code = "REMOVE_ADS", starts = past, expires = future, revoked = null),
                    grant(code = "REMOVE_ADS", starts = past, expires = future, revoked = past),
                )
                val set = EntitlementSet(grants)

                set.has("REMOVE_ADS", at = now) shouldBe true
            }
        }

        context("(applicationId, userId, entitlementCode) 단위 독립") {
            it("BBR REMOVE_ADS active여도 MV REMOVE_ADS는 별도 (다른 application)") {
                // EntitlementSet은 단일 (app, user) 단위로 만들어진다고 가정.
                // 다른 app은 별도 EntitlementSet → 독립성은 caller 책임.
                val bbrGrants = listOf(grant(code = "REMOVE_ADS", starts = past, expires = future))
                val mvGrants = emptyList<EntitlementGrant>()

                EntitlementSet(bbrGrants).has("REMOVE_ADS", at = now) shouldBe true
                EntitlementSet(mvGrants).has("REMOVE_ADS", at = now) shouldBe false
            }

            it("REMOVE_ADS active여도 BBR_PLUS는 별도 code") {
                val grants = listOf(grant(code = "REMOVE_ADS", starts = past, expires = future))
                val set = EntitlementSet(grants)

                set.has("REMOVE_ADS", at = now) shouldBe true
                set.has("BBR_PLUS", at = now) shouldBe false
            }
        }

        context("최대 만료일 조회") {
            it("active grants 중 가장 늦은 expires_at 반환") {
                val grants = listOf(
                    grant(code = "REMOVE_ADS", starts = past, expires = now.plusSeconds(100)),
                    grant(code = "REMOVE_ADS", starts = past, expires = now.plusSeconds(500)),
                    grant(code = "REMOVE_ADS", starts = past, expires = now.plusSeconds(200)),
                )
                val set = EntitlementSet(grants)

                set.maxExpiresAt("REMOVE_ADS", at = now) shouldBe now.plusSeconds(500)
            }

            it("영구(expires_at=NULL) 1건 + 기간제 → null (영구가 우선)") {
                val grants = listOf(
                    grant(code = "REMOVE_ADS", starts = past, expires = null), // 영구
                    grant(code = "REMOVE_ADS", starts = past, expires = future),
                )
                val set = EntitlementSet(grants)

                set.maxExpiresAt("REMOVE_ADS", at = now) shouldBe null
            }

            it("active 없으면 null") {
                val grants = listOf(grant(code = "REMOVE_ADS", starts = past, expires = past))
                val set = EntitlementSet(grants)

                set.maxExpiresAt("REMOVE_ADS", at = now) shouldBe null
            }
        }
    }
})

// 테스트 헬퍼
private fun grant(
    code: String = "REMOVE_ADS",
    starts: Instant,
    expires: Instant?,
    revoked: Instant? = null,
): EntitlementGrant = EntitlementGrant(
    entitlementCode = code,
    startsAt = starts,
    expiresAt = expires,
    revokedAt = revoked,
)
