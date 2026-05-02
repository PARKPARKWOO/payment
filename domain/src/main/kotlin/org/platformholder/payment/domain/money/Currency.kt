package org.platformholder.payment.domain.money

/**
 * ISO 4217 통화 코드. minorUnit은 최소 통화 단위 환산용 (KRW=1, USD=100).
 *
 * P4 Money Math: 모든 금액은 [Money.amount]에서 minor unit 정수로만 다룬다.
 */
enum class Currency(val code: String, val minorUnit: Int) {
    KRW("KRW", 1),
    USD("USD", 100),
    ;

    companion object {
        fun of(code: String): Currency = entries.firstOrNull { it.code == code }
            ?: throw IllegalArgumentException("Unsupported currency: $code")
    }
}
