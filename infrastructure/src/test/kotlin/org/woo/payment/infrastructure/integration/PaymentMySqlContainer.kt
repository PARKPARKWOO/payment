package org.woo.payment.infrastructure.integration

import org.testcontainers.containers.MySQLContainer

/**
 * Phase 1 통합 테스트용 MySQL 컨테이너 — 모든 IT 클래스에서 재사용.
 *
 * - serverTimezone=UTC (P5)
 * - utf8mb4
 * - allowPublicKeyRetrieval (Testcontainers MySQL 8 호환)
 */
object PaymentMySqlContainer : MySQLContainer<PaymentMySqlContainer>("mysql:8.0.36") {

    init {
        withDatabaseName("payment")
        withUsername("payment")
        withPassword("payment")
        withUrlParam("serverTimezone", "UTC")
        withUrlParam("characterEncoding", "UTF-8")
        withUrlParam("allowPublicKeyRetrieval", "true")
        withUrlParam("useSSL", "false")
        // 한 번만 시작 — 모든 IT 공유
        start()
    }
}
