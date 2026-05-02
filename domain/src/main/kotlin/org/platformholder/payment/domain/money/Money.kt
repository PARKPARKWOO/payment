package org.platformholder.payment.domain.money

import java.text.NumberFormat
import java.util.Locale

/**
 * P4 Money Math 값 객체.
 *
 * - 항상 minor unit 정수 ([amount] = Long, KRW=원, USD=cent).
 * - 부동소수점 사용 금지 — 생성자가 Long만 받는다.
 * - 음수 금액 금지.
 * - 동일 [currency]끼리만 가산/감산/비교.
 * - 모든 시점에 (amount, currency) 쌍으로만 흐른다.
 */
data class Money(
    val amount: Long,
    val currency: Currency,
) : Comparable<Money> {

    init {
        require(amount >= 0) { "Money amount must be non-negative, got $amount" }
    }

    operator fun plus(other: Money): Money {
        ensureSameCurrency(other)
        return Money(this.amount + other.amount, this.currency)
    }

    operator fun minus(other: Money): Money {
        ensureSameCurrency(other)
        // require로 음수 차단 → init에서도 확인되지만 의도 명시
        require(this.amount >= other.amount) {
            "Money subtraction would yield negative: $this - $other"
        }
        return Money(this.amount - other.amount, this.currency)
    }

    override fun compareTo(other: Money): Int {
        ensureSameCurrency(other)
        return this.amount.compareTo(other.amount)
    }

    /** 사람이 읽는 표시용 포맷 (감사 로그·UI 응답 X — UI는 클라이언트가 자체 포맷). */
    fun format(): String = when (currency) {
        Currency.KRW -> "${NumberFormat.getInstance(Locale.KOREA).format(amount)}원"
        Currency.USD -> "$${"%.2f".format(amount.toDouble() / currency.minorUnit)}"
    }

    private fun ensureSameCurrency(other: Money) {
        if (this.currency != other.currency) {
            throw CurrencyMismatchException(this.currency, other.currency)
        }
    }

    companion object {
        fun krw(amount: Long): Money = Money(amount, Currency.KRW)
        fun usd(centAmount: Long): Money = Money(centAmount, Currency.USD)
    }
}
