package org.woo.payment.infrastructure.integration

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import org.flywaydb.core.Flyway
import javax.sql.DataSource

/**
 * S12 — Flyway V1__01_init.sql 마이그레이션 sanity 테스트.
 *
 * Testcontainers MySQL 8을 띄워 V1 마이그레이션을 적용하고:
 *  - 모든 13개 테이블이 존재
 *  - 핵심 unique 제약 (P2 idempotency) 적용 확인
 *
 * Phase 1 구현 시 entity·repository 추가되면 본 IT에서 검증 케이스 확장.
 */
class FlywayMigrationIT : DescribeSpec({

    val container = PaymentMySqlContainer
    val dataSource: DataSource by lazy {
        org.springframework.jdbc.datasource.DriverManagerDataSource(
            container.jdbcUrl,
            container.username,
            container.password,
        ).also { it.setDriverClassName("com.mysql.cj.jdbc.Driver") }
    }

    describe("Flyway V1 init 마이그레이션") {

        it("Testcontainers MySQL에 V1 적용 후 13개 테이블 모두 생성") {
            Flyway.configure()
                .dataSource(dataSource)
                .baselineOnMigrate(true)
                .baselineVersion("0")
                .locations("classpath:db/migration")
                .load()
                .migrate()

            val expectedTables = setOf(
                "payment_product",
                "payment_price",
                "payment_store_sku_map",
                "payment_product_entitlement",
                "payment_subscription",
                "payment_order",
                "payment_transaction",
                "payment_refund",
                "entitlement_grant",
                "payment_webhook_event",
                "payment_outbox",
                "payment_audit_log",
                "reconciliation_run",
            )

            val actualTables = dataSource.connection.use { conn ->
                conn.metaData.getTables(container.databaseName, null, "%", arrayOf("TABLE"))
                    .use { rs ->
                        buildSet {
                            while (rs.next()) add(rs.getString("TABLE_NAME"))
                        }
                    }
            }

            (expectedTables - actualTables) shouldBe emptySet()
        }

        it("P2 unique 제약: payment_order의 idempotency unique가 적용됐다") {
            // payment_order에 같은 (application_id, user_id, idempotency_key) 두 번 넣으면 unique 위반.
            // 본 sanity 테스트는 인덱스 메타데이터 조회로 확인 (실제 INSERT 시도 대신 가벼운 검사).
            val rs = dataSource.connection.use { conn ->
                conn.metaData.getIndexInfo(container.databaseName, null, "payment_order", true, false)
                    .use { rs ->
                        buildSet {
                            while (rs.next()) {
                                val idxName = rs.getString("INDEX_NAME")
                                if (idxName != null) add(idxName)
                            }
                        }
                    }
            }

            rs shouldContain "uk_payment_order_idempotency"
            rs shouldContain "uk_payment_order_provider_order_id"
            rs shouldContain "uk_payment_order_google_initial_token"
        }
    }
})

private infix fun Set<String>.shouldContain(expected: String) {
    if (expected !in this) {
        throw AssertionError("Expected index '$expected' not found. Found: $this")
    }
}
