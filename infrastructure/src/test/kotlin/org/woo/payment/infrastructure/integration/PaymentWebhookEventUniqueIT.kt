package org.woo.payment.infrastructure.integration

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import org.flywaydb.core.Flyway
import java.time.Instant
import java.util.UUID

/**
 * payment_webhook_event P2 replay 차단 검증 — (provider, provider_event_id) unique.
 */
class PaymentWebhookEventUniqueIT : DescribeSpec({

    val container = PaymentMySqlContainer

    beforeSpec {
        Flyway.configure()
            .dataSource(container.jdbcUrl, container.username, container.password)
            .baselineOnMigrate(true)
            .baselineVersion("0")
            .load()
            .migrate()
    }

    describe("payment_webhook_event replay 차단") {
        it("같은 (provider, provider_event_id) 두 번째 INSERT 차단") {
            container.createConnection("").use { conn ->
                conn.autoCommit = true
                val now = Instant.now()
                val provider = "APPLE_IAP"
                val eventId = "notif-${UUID.randomUUID()}"

                conn.prepareStatement(WEBHOOK_INSERT).use { ps ->
                    bindWebhook(ps, UUID.randomUUID().toString(), provider, eventId, "DID_RENEW", true, now)
                    ps.executeUpdate() shouldBe 1
                }

                shouldThrow<java.sql.SQLException> {
                    conn.prepareStatement(WEBHOOK_INSERT).use { ps ->
                        bindWebhook(ps, UUID.randomUUID().toString(), provider, eventId, "DID_RENEW", true, now)
                        ps.executeUpdate()
                    }
                }
            }
        }

        it("다른 provider면 같은 event_id 허용") {
            container.createConnection("").use { conn ->
                conn.autoCommit = true
                val now = Instant.now()
                val eventId = "shared-${UUID.randomUUID()}"

                conn.prepareStatement(WEBHOOK_INSERT).use { ps ->
                    bindWebhook(ps, UUID.randomUUID().toString(), "APPLE_IAP", eventId, "DID_RENEW", true, now)
                    ps.executeUpdate() shouldBe 1
                }

                conn.prepareStatement(WEBHOOK_INSERT).use { ps ->
                    bindWebhook(ps, UUID.randomUUID().toString(), "GOOGLE_PLAY", eventId, "SUBSCRIPTION_PURCHASED", true, now)
                    ps.executeUpdate() shouldBe 1
                }
            }
        }
    }
})

private const val WEBHOOK_INSERT = """
    INSERT INTO payment_webhook_event
    (id, provider, provider_event_id, event_type, signature_valid, processed,
     process_attempts, raw_payload_json, received_at)
    VALUES (?, ?, ?, ?, ?, FALSE, 0, '{}', ?)
"""

private fun bindWebhook(
    ps: java.sql.PreparedStatement,
    id: String,
    provider: String,
    eventId: String,
    eventType: String,
    signatureValid: Boolean,
    now: Instant,
) {
    ps.setString(1, id)
    ps.setString(2, provider)
    ps.setString(3, eventId)
    ps.setString(4, eventType)
    ps.setBoolean(5, signatureValid)
    ps.setTimestamp(6, java.sql.Timestamp.from(now))
}
