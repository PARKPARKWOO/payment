package org.platformholder.payment.domain.order

/**
 * P6 Order 상태머신. (PRD §6.6.6)
 *
 * 비합법 전이는 [transitionTo]에서 [IllegalStateTransitionException]으로 차단.
 * Reconciler/Webhook/Confirm 등 모든 상태 변경은 본 enum의 [allowedTargets]를 통해야 한다.
 */
enum class OrderStatus {
    PENDING,
    AWAITING_CONFIRM,   // Toss 웹 confirm 진행 중
    AWAITING_VERIFY,    // IAP verify 진행 중 (Apple JWS / Google subscriptionsv2.get)
    PAID,
    PARTIAL_REFUNDED,
    REFUNDED,
    FAILED,
    CANCELED,
    CHARGEBACK,
    ;

    /**
     * 본 상태에서 [target]으로 전이 가능 여부. terminal 상태는 항상 false.
     */
    fun canTransitionTo(target: OrderStatus): Boolean = target in allowedTargets()

    /**
     * 합법 전이면 [target] 반환, 아니면 [IllegalStateTransitionException].
     */
    fun transitionTo(target: OrderStatus): OrderStatus {
        if (!canTransitionTo(target)) {
            throw IllegalStateTransitionException(this, target)
        }
        return target
    }

    /**
     * Terminal 상태인지 (변경 불가). REFUNDED/FAILED/CANCELED/CHARGEBACK.
     * PARTIAL_REFUNDED는 추가 환불 가능하므로 terminal 아님.
     */
    fun isTerminal(): Boolean = allowedTargets().isEmpty()

    private fun allowedTargets(): Set<OrderStatus> = when (this) {
        PENDING -> setOf(AWAITING_CONFIRM, AWAITING_VERIFY, CANCELED, FAILED)
        AWAITING_CONFIRM -> setOf(PAID, FAILED, CANCELED)
        AWAITING_VERIFY -> setOf(PAID, FAILED, CANCELED)
        PAID -> setOf(PARTIAL_REFUNDED, REFUNDED, CHARGEBACK)
        PARTIAL_REFUNDED -> setOf(PARTIAL_REFUNDED, REFUNDED, CHARGEBACK)
        REFUNDED, FAILED, CANCELED, CHARGEBACK -> emptySet() // terminal
    }
}
