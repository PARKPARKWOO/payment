package org.platformholder.payment.domain.idempotency

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

/**
 * P2 Idempotency: 클라이언트가 발행한 멱등키.
 *
 * 표준은 UUID v4 권장이지만 임의 문자열도 허용 (Toss/Stripe 호환).
 * 길이 8~100자. 공백/제어문자 금지. 대소문자 구분 (case-sensitive).
 */
class IdempotencyKeyTest : DescribeSpec({

    describe("IdempotencyKey 값 객체") {

        context("형식 검증") {
            it("UUID v4를 받는다") {
                val key = IdempotencyKey.of("550e8400-e29b-41d4-a716-446655440000")
                key.value shouldBe "550e8400-e29b-41d4-a716-446655440000"
            }

            it("임의 영숫자도 허용 (Toss/Stripe 스타일)") {
                val key = IdempotencyKey.of("client-retry-abc123")
                key.value shouldBe "client-retry-abc123"
            }

            it("8자 미만은 차단 (충돌 위험 ↑)") {
                shouldThrow<IllegalArgumentException> {
                    IdempotencyKey.of("short")
                }
            }

            it("100자 초과는 차단 (DB varchar(100) 한계)") {
                shouldThrow<IllegalArgumentException> {
                    IdempotencyKey.of("a".repeat(101))
                }
            }

            it("공백 포함은 차단") {
                shouldThrow<IllegalArgumentException> {
                    IdempotencyKey.of("has space here")
                }
            }

            it("제어문자 포함은 차단 (\\n, \\t)") {
                shouldThrow<IllegalArgumentException> {
                    IdempotencyKey.of("with\ttab12345")
                }
                shouldThrow<IllegalArgumentException> {
                    IdempotencyKey.of("with\nnewline")
                }
            }

            it("앞뒤 공백 trim 안 함 — 그대로 차단 (서버가 클라 키를 임의로 변형하면 안 됨)") {
                shouldThrow<IllegalArgumentException> {
                    IdempotencyKey.of("  trim-this  ")
                }
            }
        }

        context("equality (DB unique 제약과 정합)") {
            it("같은 값은 동치") {
                IdempotencyKey.of("abc-12345") shouldBe IdempotencyKey.of("abc-12345")
            }

            it("대소문자 구분 (case-sensitive)") {
                IdempotencyKey.of("ABC-12345") shouldNotBe IdempotencyKey.of("abc-12345")
            }
        }

        context("nullable 처리 (Phase 1 RENEWAL은 서버 발행이라 NULL 허용)") {
            it("of(null)은 null 반환") {
                IdempotencyKey.ofNullable(null) shouldBe null
            }
            it("of(빈 문자열)은 null 반환 (HTTP 헤더 empty 케이스)") {
                IdempotencyKey.ofNullable("") shouldBe null
            }
            it("of(공백만)도 null 반환") {
                IdempotencyKey.ofNullable("   ") shouldBe null
            }
        }
    }
})
