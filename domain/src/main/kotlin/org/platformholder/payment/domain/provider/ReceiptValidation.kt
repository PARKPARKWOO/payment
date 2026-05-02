package org.platformholder.payment.domain.provider

/**
 * P12.2 IAP 영수증 위·변조 방지.
 *
 * 클라이언트가 보낸 영수증을 서버 → 스토어 API로 검증한 결과로 매칭 강제.
 *  - bundle_id_or_package: StoreSkuMap의 등록값과 일치
 *  - userIdentifier (Apple appAccountToken / Google obfuscatedAccountId): 우리 user_id와 일치
 *
 * 다른 결과는 [Result] subclass — caller가 에러 처리 + audit + alert.
 */
object ReceiptValidation {

    fun appleRule(expectedBundleId: String, expectedUserId: String): Rule =
        Rule(expectedBundle = expectedBundleId, expectedUserId = expectedUserId)

    fun googleRule(expectedPackageName: String, expectedUserId: String): Rule =
        Rule(expectedBundle = expectedPackageName, expectedUserId = expectedUserId)

    class Rule internal constructor(
        private val expectedBundle: String,
        private val expectedUserId: String,
    ) {
        init {
            require(expectedBundle.isNotBlank()) { "expectedBundle/packageName must not be blank" }
            require(expectedUserId.isNotBlank()) { "expectedUserId must not be blank" }
        }

        fun validate(bundleId: String, userIdentifier: String?): Result {
            if (bundleId != expectedBundle) {
                return Result.BundleMismatch(expected = expectedBundle, actual = bundleId)
            }
            if (userIdentifier == null || userIdentifier != expectedUserId) {
                return Result.UserMismatch(expected = expectedUserId, actual = userIdentifier)
            }
            return Result.Ok
        }
    }

    sealed class Result {
        abstract val errorCode: String?

        data object Ok : Result() {
            override val errorCode: String? = null
        }

        data class BundleMismatch(val expected: String, val actual: String) : Result() {
            override val errorCode = "RECEIPT_BUNDLE_MISMATCH"
        }

        data class UserMismatch(val expected: String, val actual: String?) : Result() {
            override val errorCode = "RECEIPT_USER_MISMATCH"
        }
    }
}
