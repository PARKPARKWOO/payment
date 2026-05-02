package org.platformholder.payment.domain.money

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class MoneyTest : DescribeSpec({

    describe("Money 값 객체 (P4 Money Math)") {

        context("정수(bigint) + currency 강제") {
            it("KRW 9_900은 amount=9900 currency=KRW로 생성된다") {
                val price = Money.krw(9_900)

                price.amount shouldBe 9_900L
                price.currency shouldBe Currency.KRW
            }

            it("USD 99센트는 amount=99 currency=USD로 생성된다 (cent 단위)") {
                val price = Money.usd(99)

                price.amount shouldBe 99L
                price.currency shouldBe Currency.USD
            }
        }

        context("음수 금액 차단") {
            it("음수 amount로 생성하면 IllegalArgumentException") {
                shouldThrow<IllegalArgumentException> {
                    Money.krw(-1)
                }
            }

            it("0원은 허용된다 (free trial · zero-amount entitlement 케이스)") {
                val zero = Money.krw(0)
                zero.amount shouldBe 0L
            }
        }

        context("동일 통화끼리만 가산·감산") {
            it("KRW + KRW = KRW") {
                val a = Money.krw(1_000)
                val b = Money.krw(2_500)

                val sum = a + b

                sum.amount shouldBe 3_500L
                sum.currency shouldBe Currency.KRW
            }

            it("KRW + USD는 CurrencyMismatchException") {
                val krw = Money.krw(1_000)
                val usd = Money.usd(100)

                shouldThrow<CurrencyMismatchException> {
                    krw + usd
                }
            }

            it("KRW - KRW = KRW") {
                val a = Money.krw(5_000)
                val b = Money.krw(2_000)

                val diff = a - b

                diff.amount shouldBe 3_000L
            }

            it("감산 결과가 음수면 IllegalArgumentException (음수 금액 차단 invariant)") {
                val a = Money.krw(1_000)
                val b = Money.krw(2_000)

                shouldThrow<IllegalArgumentException> {
                    a - b
                }
            }
        }

        context("비교 연산") {
            it("같은 통화에서 amount 비교") {
                Money.krw(1_000) shouldBe Money.krw(1_000)
                (Money.krw(2_000) > Money.krw(1_000)) shouldBe true
                (Money.krw(500) < Money.krw(1_000)) shouldBe true
            }

            it("다른 통화 비교는 CurrencyMismatchException") {
                shouldThrow<CurrencyMismatchException> {
                    Money.krw(1_000).compareTo(Money.usd(100))
                }
            }
        }

        context("amount 표현") {
            it("KRW 9900을 사람 표시용으로 9,900원으로 포맷") {
                Money.krw(9_900).format() shouldBe "9,900원"
            }

            it("USD 9999센트를 사람 표시용으로 \$99.99로 포맷") {
                Money.usd(9_999).format() shouldBe "$99.99"
            }
        }

        context("부동소수점 차단 (P4)") {
            // 컴파일 타임에 차단되어야 한다 — Money 생성자가 Long만 받음.
            // 본 테스트는 'Long으로 정확히 표현되는 값'만 받아들이는지 확인.
            it("Long 최대치 근처 큰 금액도 정확히 보존된다") {
                val big = Money.krw(Long.MAX_VALUE - 1)
                big.amount shouldBe Long.MAX_VALUE - 1
            }
        }
    }
})
