package org.platformholder.payment.domain.idempotency

/**
 * P2 Idempotency Key.
 *
 * 클라이언트가 발행, 서버는 그대로 저장 (변형 금지). DB unique 제약과 1:1 매핑.
 *
 * - 길이 8~100자 (varchar(100) 한계 + 충돌 회피)
 * - 공백/제어문자 금지
 * - 대소문자 구분
 */
@JvmInline
value class IdempotencyKey private constructor(val value: String) {

    companion object {
        private const val MIN_LENGTH = 8
        private const val MAX_LENGTH = 100
        private val INVALID_CHARS = Regex("[\\s\\p{Cntrl}]")

        fun of(value: String): IdempotencyKey {
            require(value.length in MIN_LENGTH..MAX_LENGTH) {
                "IdempotencyKey length must be in [$MIN_LENGTH, $MAX_LENGTH], got ${value.length}"
            }
            require(!INVALID_CHARS.containsMatchIn(value)) {
                "IdempotencyKey must not contain whitespace or control characters: '$value'"
            }
            return IdempotencyKey(value)
        }

        fun ofNullable(value: String?): IdempotencyKey? {
            if (value.isNullOrBlank()) return null
            return of(value)
        }
    }
}
