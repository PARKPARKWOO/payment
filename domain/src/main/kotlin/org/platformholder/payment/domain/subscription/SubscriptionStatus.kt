package org.platformholder.payment.domain.subscription

/**
 * P6 Subscription 상태머신 (PRD §6.6.6 + §7.6).
 *
 * Phase 1: NRS/SUBS_PREPAID는 PENDING → AWAITING_VERIFY → ACTIVE → EXPIRED 흐름.
 * Phase 2: SUBS 자동갱신은 ACTIVE → AWAITING_RENEWAL → ACTIVE 반복 + PAST_DUE/GRACE 처리.
 *
 * R11: AWAITING_REVOKE는 폐기됨 (top_up_block 흐름이 extend로 통일되면서 제거).
 */
enum class SubscriptionStatus {
    PENDING,
    AWAITING_CONFIRM,    // Toss 빌링 confirm 진행 중
    AWAITING_VERIFY,     // IAP verify 진행 중
    ACTIVE,
    AWAITING_RENEWAL,    // 자동 갱신 트랜잭션 진행 중 (Phase 2)
    PAST_DUE,            // 갱신 실패, 재시도 진행 중 (Phase 2)
    GRACE,               // 유예기간 (Phase 2)
    CANCELED,            // 자동 갱신 중단 예약. 현재 기간까지 유지
    EXPIRED,             // 만료 (terminal)
    REVOKED,             // 환불·차지백 즉시 회수 (terminal)
    FAILED,              // 가입 실패 (terminal)
    ;

    fun canTransitionTo(target: SubscriptionStatus): Boolean = target in allowedTargets()

    fun transitionTo(target: SubscriptionStatus): SubscriptionStatus {
        if (!canTransitionTo(target)) {
            throw IllegalStateTransitionException(this, target)
        }
        return target
    }

    fun isTerminal(): Boolean = allowedTargets().isEmpty()

    private fun allowedTargets(): Set<SubscriptionStatus> = when (this) {
        PENDING -> setOf(AWAITING_CONFIRM, AWAITING_VERIFY, FAILED, CANCELED)
        AWAITING_CONFIRM -> setOf(ACTIVE, FAILED, CANCELED)
        AWAITING_VERIFY -> setOf(ACTIVE, FAILED, CANCELED)
        ACTIVE -> setOf(AWAITING_RENEWAL, PAST_DUE, GRACE, CANCELED, EXPIRED, REVOKED)
        AWAITING_RENEWAL -> setOf(ACTIVE, PAST_DUE)
        PAST_DUE -> setOf(ACTIVE, GRACE, CANCELED, EXPIRED, REVOKED)
        GRACE -> setOf(ACTIVE, EXPIRED, REVOKED)
        CANCELED -> setOf(EXPIRED, REVOKED)
        EXPIRED, REVOKED, FAILED -> emptySet() // terminal
    }
}
