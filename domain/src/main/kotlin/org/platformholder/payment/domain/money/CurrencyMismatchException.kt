package org.platformholder.payment.domain.money

class CurrencyMismatchException(
    val left: Currency,
    val right: Currency,
) : RuntimeException("Currency mismatch: $left vs $right")
