package org.platformholder.payment.domain.order

/**
 * P6 비합법 상태 전이. audit + alert 대상.
 *
 * 메시지 포맷은 audit_log·로그·Telegram alert에 그대로 사용 가능.
 */
class IllegalStateTransitionException(
    val from: OrderStatus,
    val to: OrderStatus,
) : RuntimeException("Illegal Order state transition: $from → $to")
