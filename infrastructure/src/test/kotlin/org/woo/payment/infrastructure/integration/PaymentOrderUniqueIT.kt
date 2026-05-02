package org.woo.payment.infrastructure.integration

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.flywaydb.core.Flyway
import org.platformholder.payment.domain.order.OrderStatus
import org.springframework.dao.DataIntegrityViolationException
import org.woo.payment.infrastructure.persistence.order.PaymentOrderEntity
import org.woo.payment.infrastructure.persistence.order.PaymentOrderRepository
import java.time.Instant
import java.util.UUID

/**
 * P2 Idempotency unique 제약 실 INSERT 시도 검증.
 *
 * 검증 케이스:
 *  1. (provider, provider_order_id) unique
 *  2. (application_id, user_id, idempotency_key) unique
 *  3. Google INITIAL purchaseToken: kind='INITIAL'에만 unique 적용 (RENEWAL은 같은 token 공존)
 */
class PaymentOrderUniqueIT : DescribeSpec({

    val container = PaymentMySqlContainer

    beforeSpec {
        Flyway.configure()
            .dataSource(container.jdbcUrl, container.username, container.password)
            .baselineOnMigrate(true)
            .baselineVersion("0")
            .load()
            .migrate()
    }

    // 본 IT는 Spring 부팅 없이 JpaRepository proxy를 직접 사용 — 별도 IT 부팅 cost 회피.
    // 실제 환경에서는 @SpringBootTest + @TestPropertySource로 inject.
    // (S14 단계에서는 unique 제약 행동만 검증하면 됨)

    describe("P2 unique 제약") {
        it("같은 (provider, provider_order_id) 중복 INSERT는 DataIntegrityViolationException") {
            // 본 테스트는 실제 Spring context 없이 raw JDBC로 검증
            container.createConnection("").use { conn ->
                conn.autoCommit = true
                val now = Instant.now()
                val id1 = UUID.randomUUID().toString()
                val id2 = UUID.randomUUID().toString()
                val provider = "TOSS"
                val providerOrderId = "ORDER-${UUID.randomUUID()}"

                conn.prepareStatement(INSERT_SQL).use { ps ->
                    bindOrder(ps, id1, provider, providerOrderId, "INITIAL", "ik-${UUID.randomUUID()}", null, now)
                    ps.executeUpdate()
                }

                val ex = shouldThrow<java.sql.SQLException> {
                    conn.prepareStatement(INSERT_SQL).use { ps ->
                        bindOrder(ps, id2, provider, providerOrderId, "INITIAL", "ik-${UUID.randomUUID()}", null, now)
                        ps.executeUpdate()
                    }
                }
                (ex.message?.contains("Duplicate entry") ?: false) shouldBe true
            }
        }

        it("같은 (application_id, user_id, idempotency_key) 중복은 차단") {
            container.createConnection("").use { conn ->
                conn.autoCommit = true
                val now = Instant.now()
                val idempotencyKey = "client-key-${UUID.randomUUID()}"

                conn.prepareStatement(INSERT_SQL).use { ps ->
                    bindOrder(ps, UUID.randomUUID().toString(), "APPLE_IAP", "txn-1", "INITIAL", idempotencyKey, null, now)
                    ps.executeUpdate()
                }

                val ex = shouldThrow<java.sql.SQLException> {
                    conn.prepareStatement(INSERT_SQL).use { ps ->
                        bindOrder(ps, UUID.randomUUID().toString(), "APPLE_IAP", "txn-2", "INITIAL", idempotencyKey, null, now)
                        ps.executeUpdate()
                    }
                }
                (ex.message?.contains("Duplicate") ?: false) shouldBe true
            }
        }

        it("Google INITIAL: 같은 (provider, purchase_token, kind=INITIAL) 중복 차단") {
            container.createConnection("").use { conn ->
                conn.autoCommit = true
                val now = Instant.now()
                val token = "purchase-token-${UUID.randomUUID()}"

                conn.prepareStatement(INSERT_SQL).use { ps ->
                    bindOrder(
                        ps, UUID.randomUUID().toString(), "GOOGLE_PLAY",
                        "GPA.${UUID.randomUUID()}", "INITIAL",
                        "ik-${UUID.randomUUID()}", token, now,
                    )
                    ps.executeUpdate()
                }

                val ex = shouldThrow<java.sql.SQLException> {
                    conn.prepareStatement(INSERT_SQL).use { ps ->
                        bindOrder(
                            ps, UUID.randomUUID().toString(), "GOOGLE_PLAY",
                            "GPA.${UUID.randomUUID()}", "INITIAL",
                            "ik-${UUID.randomUUID()}", token, now,
                        )
                        ps.executeUpdate()
                    }
                }
                (ex.message?.contains("Duplicate") ?: false) shouldBe true
            }
        }

        it("Google RENEWAL: 같은 purchase_token으로 여러 row 가능 (unique 적용 안 됨)") {
            container.createConnection("").use { conn ->
                conn.autoCommit = true
                val now = Instant.now()
                val token = "renewal-token-${UUID.randomUUID()}"

                // 같은 token으로 RENEWAL 3건 → 모두 통과해야 함
                repeat(3) { i ->
                    conn.prepareStatement(INSERT_SQL).use { ps ->
                        bindOrder(
                            ps, UUID.randomUUID().toString(), "GOOGLE_PLAY",
                            "GPA.RENEWAL.$i.${UUID.randomUUID()}", "RENEWAL",
                            null, token, now.plusSeconds(i.toLong()),
                        )
                        ps.executeUpdate() shouldBe 1
                    }
                }
            }
        }
    }
})

private const val INSERT_SQL = """
    INSERT INTO payment_order
    (id, application_id, user_id, product_id, price_id, channel, kind, status,
     amount, currency, provider, provider_order_id, provider_purchase_token,
     idempotency_key, version, acknowledge_attempts, created_at, updated_at)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, 0, ?, ?)
"""

private fun bindOrder(
    ps: java.sql.PreparedStatement,
    id: String,
    provider: String,
    providerOrderId: String,
    kind: String,
    idempotencyKey: String?,
    purchaseToken: String?,
    now: Instant,
) {
    ps.setString(1, id)
    ps.setString(2, "app-test")
    ps.setString(3, "user-test")
    ps.setString(4, "product-test")
    ps.setString(5, "price-test")
    ps.setString(6, "WEB")
    ps.setString(7, kind)
    ps.setString(8, OrderStatus.PENDING.name)
    ps.setLong(9, 9_900)
    ps.setString(10, "KRW")
    ps.setString(11, provider)
    ps.setString(12, providerOrderId)
    ps.setString(13, purchaseToken)
    ps.setString(14, idempotencyKey)
    ps.setTimestamp(15, java.sql.Timestamp.from(now))
    ps.setTimestamp(16, java.sql.Timestamp.from(now))
}
