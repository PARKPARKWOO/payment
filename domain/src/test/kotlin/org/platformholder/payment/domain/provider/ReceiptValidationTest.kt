package org.platformholder.payment.domain.provider

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

/**
 * Provider verify의 hijacking 방지 도메인 규칙 (PRD §12.2).
 *
 * 클라이언트가 보낸 영수증/JWS는 신뢰 X — 서버가 스토어 API 검증한 결과로 매칭 강제.
 *  - bundle_id_or_package: StoreSkuMap과 일치
 *  - userIdentifier (Apple appAccountToken / Google obfuscatedAccountId): 우리 user_id와 일치
 *
 * 다르면 RECEIPT_USER_MISMATCH / RECEIPT_BUNDLE_MISMATCH (audit + alert).
 */
class ReceiptValidationTest : DescribeSpec({

    describe("Apple Receipt 검증 규칙") {

        context("bundle_id 매칭") {
            it("일치하면 통과") {
                val rule = ReceiptValidation.appleRule(
                    expectedBundleId = "com.platformholder.bbr",
                    expectedUserId = "user-123",
                )

                val result = rule.validate(
                    bundleId = "com.platformholder.bbr",
                    userIdentifier = "user-123",
                )

                result shouldBe ReceiptValidation.Result.Ok
            }

            it("불일치는 BundleMismatch") {
                val rule = ReceiptValidation.appleRule(
                    expectedBundleId = "com.platformholder.bbr",
                    expectedUserId = "user-123",
                )

                val result = rule.validate(
                    bundleId = "com.attacker.fake",
                    userIdentifier = "user-123",
                )

                (result is ReceiptValidation.Result.BundleMismatch) shouldBe true
            }
        }

        context("appAccountToken == user_id 매칭 (영수증 hijacking 방지)") {
            it("일치하면 통과") {
                val rule = ReceiptValidation.appleRule(
                    expectedBundleId = "com.platformholder.bbr",
                    expectedUserId = "user-123",
                )

                val result = rule.validate(
                    bundleId = "com.platformholder.bbr",
                    userIdentifier = "user-123",
                )

                result shouldBe ReceiptValidation.Result.Ok
            }

            it("불일치는 UserMismatch — 다른 사용자 영수증으로 권한 탈취 시도") {
                val rule = ReceiptValidation.appleRule(
                    expectedBundleId = "com.platformholder.bbr",
                    expectedUserId = "user-123",
                )

                val result = rule.validate(
                    bundleId = "com.platformholder.bbr",
                    userIdentifier = "attacker-456",
                )

                (result is ReceiptValidation.Result.UserMismatch) shouldBe true
            }

            it("appAccountToken NULL이면 UserMismatch (가입 시 발급 누락 — 거부)") {
                val rule = ReceiptValidation.appleRule(
                    expectedBundleId = "com.platformholder.bbr",
                    expectedUserId = "user-123",
                )

                val result = rule.validate(
                    bundleId = "com.platformholder.bbr",
                    userIdentifier = null,
                )

                (result is ReceiptValidation.Result.UserMismatch) shouldBe true
            }
        }
    }

    describe("Google purchase 검증 규칙") {

        context("packageName 매칭") {
            it("일치하면 통과") {
                val rule = ReceiptValidation.googleRule(
                    expectedPackageName = "com.platformholder.bbr",
                    expectedUserId = "user-123",
                )

                val result = rule.validate(
                    bundleId = "com.platformholder.bbr",
                    userIdentifier = "user-123",
                )

                result shouldBe ReceiptValidation.Result.Ok
            }

            it("불일치는 BundleMismatch") {
                val rule = ReceiptValidation.googleRule(
                    expectedPackageName = "com.platformholder.bbr",
                    expectedUserId = "user-123",
                )

                val result = rule.validate(
                    bundleId = "com.attacker.fake",
                    userIdentifier = "user-123",
                )

                (result is ReceiptValidation.Result.BundleMismatch) shouldBe true
            }
        }

        context("obfuscatedAccountId == user_id") {
            it("일치 통과 / 불일치는 UserMismatch") {
                val rule = ReceiptValidation.googleRule(
                    expectedPackageName = "com.platformholder.bbr",
                    expectedUserId = "user-123",
                )

                rule.validate("com.platformholder.bbr", "user-123") shouldBe ReceiptValidation.Result.Ok
                (rule.validate("com.platformholder.bbr", "attacker") is ReceiptValidation.Result.UserMismatch) shouldBe true
            }
        }
    }

    describe("결과 처리") {
        it("Ok가 아닌 결과는 hijacking 시도로 간주 — Result.errorCode 노출") {
            val mismatch = ReceiptValidation.Result.UserMismatch(
                expected = "user-123",
                actual = "attacker",
            )
            mismatch.errorCode shouldBe "RECEIPT_USER_MISMATCH"

            val bundleMismatch = ReceiptValidation.Result.BundleMismatch(
                expected = "com.platformholder.bbr",
                actual = "com.fake",
            )
            bundleMismatch.errorCode shouldBe "RECEIPT_BUNDLE_MISMATCH"
        }
    }

    describe("invalid 설정 차단") {
        it("expectedBundleId 비어있으면 IllegalArgumentException") {
            shouldThrow<IllegalArgumentException> {
                ReceiptValidation.appleRule(expectedBundleId = "", expectedUserId = "u")
            }
        }
        it("expectedUserId 비어있으면 IllegalArgumentException") {
            shouldThrow<IllegalArgumentException> {
                ReceiptValidation.googleRule(expectedPackageName = "p", expectedUserId = "")
            }
        }
    }
})
