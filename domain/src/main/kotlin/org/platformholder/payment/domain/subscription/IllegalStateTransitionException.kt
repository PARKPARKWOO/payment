package org.platformholder.payment.domain.subscription

class IllegalStateTransitionException(
    val from: SubscriptionStatus,
    val to: SubscriptionStatus,
) : RuntimeException("Illegal Subscription state transition: $from → $to")
