package org.woo.payment.infrastructure.integration

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import org.flywaydb.core.Flyway
import org.platformholder.payment.domain.order.OrderStatus
import java.time.Instant
import java.util.UUID

/**
 * payment_transaction P2 unique 검증.
 *  - (provider, provider_payment_key) unique
 *  - (subscription_id, period_end, type) unique — 같은 구독+같은 주기 중복 차단
 */
class PaymentTransactionUniqueIT : DescribeSpec({

    val container = PaymentMySqlContainer

    beforeSpec {
        Flyway.configure()
            .dataSource(container.jdbcUrl, container.username, container.password)
            .baselineOnMigrate(true)
            .baselineVersion("0")
            .load()
            .migrate()
    }

    describe("payment_transaction unique") {

        it("같은 (provider, provider_payment_key) 중복 INSERT 차단") {
            container.createConnection("").use { conn ->
                conn.autoCommit = true
                val now = Instant.now()
                val orderId = insertOrder(conn, now)
                val paymentKey = "pk-${UUID.randomUUID()}"

                conn.prepareStatement(TXN_INSERT).use { ps ->
                    bindTxn(ps, UUID.randomUUID().toString(), orderId, null, "APPROVE", "TOSS", paymentKey, null, null, now)
                    ps.executeUpdate() shouldBe 1
                }

                shouldThrow<java.sql.SQLException> {
                    conn.prepareStatement(TXN_INSERT).use { ps ->
                        bindTxn(ps, UUID.randomUUID().toString(), orderId, null, "REFUND", "TOSS", paymentKey, null, null, now)
                        ps.executeUpdate()
                    }
                }
            }
        }

        it("같은 (subscription_id, period_end, type) 중복 RENEWAL 차단 (구독 갱신 멱등)") {
            container.createConnection("").use { conn ->
                conn.autoCommit = true
                val now = Instant.now()
                val periodEnd = now.plusSeconds(86_400 * 30)
                val subId = insertSubscription(conn, now, periodEnd)
                val orderId1 = insertOrder(conn, now, subscriptionId = subId, kind = "RENEWAL", providerOrderId = "GPA.1")
                val orderId2 = insertOrder(conn, now, subscriptionId = subId, kind = "RENEWAL", providerOrderId = "GPA.2")

                conn.prepareStatement(TXN_INSERT).use { ps ->
                    bindTxn(
                        ps, UUID.randomUUID().toString(), orderId1, subId, "RENEWAL", "GOOGLE_PLAY",
                        "key-1", periodEnd.minusSeconds(86_400 * 30), periodEnd, now,
                    )
                    ps.executeUpdate() shouldBe 1
                }

                // 다른 provider_payment_key지만 같은 (sub, period_end, type) → 차단
                shouldThrow<java.sql.SQLException> {
                    conn.prepareStatement(TXN_INSERT).use { ps ->
                        bindTxn(
                            ps, UUID.randomUUID().toString(), orderId2, subId, "RENEWAL", "GOOGLE_PLAY",
                            "key-2", periodEnd.minusSeconds(86_400 * 30), periodEnd, now,
                        )
                        ps.executeUpdate()
                    }
                }
            }
        }

        it("REFUND 여러 번은 같은 (sub, period_end, type) unique 영향 없음 (sub_id NULL이라 NULL은 unique 무관)") {
            container.createConnection("").use { conn ->
                conn.autoCommit = true
                val now = Instant.now()
                val orderId = insertOrder(conn, now)

                // sub_id=null + period_end=null 으로 REFUND 2회 → 둘 다 통과
                repeat(2) { i ->
                    conn.prepareStatement(TXN_INSERT).use { ps ->
                        bindTxn(
                            ps, UUID.randomUUID().toString(), orderId, null, "REFUND", "TOSS",
                            "refund-key-$i-${UUID.randomUUID()}", null, null, now,
                        )
                        ps.executeUpdate() shouldBe 1
                    }
                }
            }
        }
    }
})

private const val TXN_INSERT = """
    INSERT INTO payment_transaction
    (id, order_id, subscription_id, type, status, provider, provider_payment_key,
     period_start, period_end, amount, currency, raw_payload_json, processed_at, created_at)
    VALUES (?, ?, ?, ?, 'SUCCEEDED', ?, ?, ?, ?, 9900, 'KRW', NULL, ?, ?)
"""

private fun bindTxn(
    ps: java.sql.PreparedStatement,
    id: String,
    orderId: String,
    subId: String?,
    type: String,
    provider: String,
    paymentKey: String,
    periodStart: Instant?,
    periodEnd: Instant?,
    now: Instant,
) {
    ps.setString(1, id)
    ps.setString(2, orderId)
    ps.setString(3, subId)
    ps.setString(4, type)
    ps.setString(5, provider)
    ps.setString(6, paymentKey)
    ps.setObject(7, periodStart?.let { java.sql.Timestamp.from(it) })
    ps.setObject(8, periodEnd?.let { java.sql.Timestamp.from(it) })
    ps.setTimestamp(9, java.sql.Timestamp.from(now))
    ps.setTimestamp(10, java.sql.Timestamp.from(now))
}

internal fun insertOrder(
    conn: java.sql.Connection,
    now: Instant,
    subscriptionId: String? = null,
    kind: String = "INITIAL",
    providerOrderId: String = "ord-${UUID.randomUUID()}",
): String {
    val id = UUID.randomUUID().toString()
    val sql = """
        INSERT INTO payment_order (id, application_id, user_id, product_id, price_id,
        subscription_id, channel, kind, status, amount, currency, provider, provider_order_id,
        version, acknowledge_attempts, idempotency_key, created_at, updated_at)
        VALUES (?, 'app', 'user', 'product', 'price', ?, 'WEB', ?, ?, 9900, 'KRW', 'TOSS',
                ?, 0, 0, ?, ?, ?)
    """
    conn.prepareStatement(sql).use { ps ->
        ps.setString(1, id)
        ps.setString(2, subscriptionId)
        ps.setString(3, kind)
        ps.setString(4, OrderStatus.PAID.name)
        ps.setString(5, providerOrderId)
        ps.setString(6, "ik-${UUID.randomUUID()}")
        ps.setTimestamp(7, java.sql.Timestamp.from(now))
        ps.setTimestamp(8, java.sql.Timestamp.from(now))
        ps.executeUpdate()
    }
    return id
}

internal fun insertSubscription(
    conn: java.sql.Connection,
    now: Instant,
    periodEnd: Instant,
): String {
    val id = UUID.randomUUID().toString()
    val sql = """
        INSERT INTO payment_subscription
        (id, application_id, user_id, product_id, price_id, channel, status,
         current_period_start, current_period_end, cancel_at_period_end,
         provider, version, created_at, updated_at)
        VALUES (?, 'app', 'user', 'product', 'price', 'ANDROID', 'ACTIVE',
                ?, ?, FALSE, 'GOOGLE_PLAY', 0, ?, ?)
    """
    conn.prepareStatement(sql).use { ps ->
        ps.setString(1, id)
        ps.setTimestamp(2, java.sql.Timestamp.from(now))
        ps.setTimestamp(3, java.sql.Timestamp.from(periodEnd))
        ps.setTimestamp(4, java.sql.Timestamp.from(now))
        ps.setTimestamp(5, java.sql.Timestamp.from(now))
        ps.executeUpdate()
    }
    return id
}
