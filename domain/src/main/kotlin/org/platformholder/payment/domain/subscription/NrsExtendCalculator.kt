package org.platformholder.payment.domain.subscription

import java.time.Duration
import java.time.Instant

/**
 * Apple NRS / Google SUBS_PREPAID 활성 중 재구매 시 만료일 누적 계산.
 *
 * 규칙 (PRD §6.3 Phase C, R10/R11):
 *   newExpiresAt = base + duration
 *   where base = (active 있고 만료 전이면) activeExpiresAt
 *                (else)                     purchaseDate
 *
 * → 사용자 결제 100% 보장: 결과는 항상 `purchaseDate + duration` 이상.
 *
 * Apple NRS는 자체 계산이 표준 (Apple은 expiryTime 응답을 안 줌).
 * Google SUBS_PREPAID는 Google `subscriptionsv2.get` 응답의 `lineItems[].expiryTime`이
 * 실제 source of truth — 본 계산은 sanity check용. (§18.1 Phase 1 known issues)
 */
object NrsExtendCalculator {

    fun calculate(
        activeExpiresAt: Instant?,
        purchaseDate: Instant,
        duration: Duration,
    ): Instant {
        require(!duration.isZero && !duration.isNegative) {
            "Duration must be positive, got $duration"
        }

        val base = when {
            activeExpiresAt == null -> purchaseDate
            activeExpiresAt > purchaseDate -> activeExpiresAt
            else -> purchaseDate // 이미 만료된 active는 무시
        }
        return base.plus(duration)
    }
}
