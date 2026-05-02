-- Payment Service initial schema (PRD §7).
-- Mirror-View Flyway 컨벤션 (V{N}__{NN}_{description}.sql) 따름.
--
-- 정합성 9대 원칙 (§2.5) 모든 테이블에 적용:
--   - 시간: UTC Instant (DATETIME(6))
--   - 금액: bigint + currency (P4)
--   - append-only 테이블: payment_transaction, entitlement_grant, payment_audit_log, payment_outbox
--   - optimistic lock: payment_order, payment_subscription에 version 컬럼

-- ============================================================
-- 7.1 payment_product
-- ============================================================
CREATE TABLE `payment_product`
(
    `id`               VARCHAR(36) NOT NULL,
    `application_id`   VARCHAR(36) NOT NULL,
    `product_code`     VARCHAR(100) NOT NULL,
    `type`             VARCHAR(40) NOT NULL COMMENT 'SUBSCRIPTION / NON_RENEWING_SUBSCRIPTION / NON_CONSUMABLE / CONSUMABLE / DONATION',
    `name`             VARCHAR(100) NOT NULL,
    `description`      VARCHAR(500),
    `status`           VARCHAR(20) NOT NULL COMMENT 'ACTIVE / INACTIVE / ARCHIVED',
    `metadata_json`    JSON,
    `created_at`       DATETIME(6) NOT NULL,
    `updated_at`       DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_payment_product_app_code` (`application_id`, `product_code`),
    KEY `idx_payment_product_app_status` (`application_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7.2 payment_price
-- ============================================================
CREATE TABLE `payment_price`
(
    `id`                  VARCHAR(36) NOT NULL,
    `product_id`          VARCHAR(36) NOT NULL,
    `price_code`          VARCHAR(100) NOT NULL,
    `currency`            VARCHAR(3) NOT NULL COMMENT 'ISO 4217',
    `amount`              BIGINT NOT NULL COMMENT 'P4 — minor unit (KRW=원, USD=cent). 부동소수점 금지',
    `billing_period`      VARCHAR(20) NOT NULL COMMENT 'MONTH / YEAR / NONE',
    `provider`            VARCHAR(30) NOT NULL COMMENT 'TOSS / APPLE_IAP / GOOGLE_PLAY / STRIPE',
    `provider_product_id` VARCHAR(200),
    `provider_price_id`   VARCHAR(200),
    `status`              VARCHAR(20) NOT NULL,
    `created_at`          DATETIME(6) NOT NULL,
    `updated_at`          DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_payment_price_product` (`product_id`),
    CONSTRAINT `fk_payment_price_product` FOREIGN KEY (`product_id`) REFERENCES `payment_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7.2b payment_store_sku_map (★ IAP 필수)
-- ============================================================
CREATE TABLE `payment_store_sku_map`
(
    `id`                    VARCHAR(36) NOT NULL,
    `product_id`            VARCHAR(36) NOT NULL,
    `provider`              VARCHAR(30) NOT NULL COMMENT 'APPLE_IAP / GOOGLE_PLAY',
    `store_sku`             VARCHAR(200) NOT NULL,
    `bundle_id_or_package`  VARCHAR(200) NOT NULL,
    `store_product_type`    VARCHAR(40) NOT NULL COMMENT 'Apple: CONSUMABLE/NON_CONSUMABLE/NON_RENEWING_SUBSCRIPTION/AUTO_RENEWABLE_SUBSCRIPTION. Google: INAPP_NON_CONSUMABLE/INAPP_CONSUMABLE/SUBS/SUBS_PREPAID',
    `status`                VARCHAR(20) NOT NULL,
    `created_at`            DATETIME(6) NOT NULL,
    `updated_at`            DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_store_sku_map_provider_sku_bundle` (`provider`, `store_sku`, `bundle_id_or_package`),
    KEY `idx_store_sku_map_product_provider` (`product_id`, `provider`),
    CONSTRAINT `fk_store_sku_map_product` FOREIGN KEY (`product_id`) REFERENCES `payment_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7.3 payment_product_entitlement
-- ============================================================
CREATE TABLE `payment_product_entitlement`
(
    `id`                VARCHAR(36) NOT NULL,
    `product_id`        VARCHAR(36) NOT NULL,
    `entitlement_code`  VARCHAR(100) NOT NULL COMMENT 'REMOVE_ADS / BBR_PLUS / MV_PLUS',
    `duration_policy`   VARCHAR(30) NOT NULL COMMENT 'SUBSCRIPTION_PERIOD / LIFETIME / DAYS',
    `duration_days`     INT,
    `created_at`        DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_product_entitlement_product` (`product_id`),
    CONSTRAINT `fk_product_entitlement_product` FOREIGN KEY (`product_id`) REFERENCES `payment_product` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7.6 payment_subscription (먼저 생성 — order가 FK 참조)
-- ============================================================
CREATE TABLE `payment_subscription`
(
    `id`                          VARCHAR(36) NOT NULL,
    `application_id`              VARCHAR(36) NOT NULL,
    `user_id`                     VARCHAR(36) NOT NULL,
    `product_id`                  VARCHAR(36) NOT NULL,
    `price_id`                    VARCHAR(36) NOT NULL,
    `channel`                     VARCHAR(20) NOT NULL COMMENT 'WEB / IOS / ANDROID',
    `status`                      VARCHAR(30) NOT NULL,
    `current_period_start`        DATETIME(6) NOT NULL,
    `current_period_end`          DATETIME(6) NOT NULL,
    `expected_next_renewal_at`    DATETIME(6),
    `grace_expires_at`            DATETIME(6),
    `cancel_at_period_end`        BOOLEAN NOT NULL DEFAULT FALSE,
    `canceled_at`                 DATETIME(6),
    `revoked_at`                  DATETIME(6),
    `cancel_reason`               VARCHAR(100),
    `provider`                    VARCHAR(30) NOT NULL,
    `provider_subscription_id`    VARCHAR(200) COMMENT '현재 활성 Provider 식별자. Toss billingKey / Apple originalTransactionId / Google purchaseToken (top-up 시 갱신)',
    `version`                     INT NOT NULL DEFAULT 0 COMMENT 'P7 optimistic lock',
    `created_at`                  DATETIME(6) NOT NULL,
    `updated_at`                  DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_payment_subscription_provider` (`provider`, `provider_subscription_id`),
    KEY `idx_payment_subscription_app_user_status` (`application_id`, `user_id`, `status`),
    KEY `idx_payment_subscription_renewal_check` (`status`, `expected_next_renewal_at`),
    KEY `idx_payment_subscription_grace_check` (`status`, `grace_expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7.4 payment_order
-- ============================================================
CREATE TABLE `payment_order`
(
    `id`                            VARCHAR(36) NOT NULL,
    `application_id`                VARCHAR(36) NOT NULL,
    `user_id`                       VARCHAR(36) NOT NULL,
    `product_id`                    VARCHAR(36) NOT NULL,
    `price_id`                      VARCHAR(36) NOT NULL,
    `subscription_id`               VARCHAR(36) COMMENT '구독의 첫 결제·갱신은 이 컬럼으로 묶임',
    `channel`                       VARCHAR(20) NOT NULL,
    `kind`                          VARCHAR(20) NOT NULL COMMENT 'INITIAL / RENEWAL',
    `status`                        VARCHAR(30) NOT NULL,
    `amount`                        BIGINT NOT NULL,
    `currency`                      VARCHAR(3) NOT NULL,
    `provider`                      VARCHAR(30) NOT NULL,
    `provider_order_id`             VARCHAR(200) COMMENT 'Toss client orderId / Apple transactionId / Google orderId(GPA.XXXX)',
    `provider_purchase_token`       VARCHAR(200) COMMENT 'Google 전용. products.get/subscriptionsv2.get 입력 키',
    `idempotency_key`               VARCHAR(100),
    `version`                       INT NOT NULL DEFAULT 0,
    `acknowledge_status`            VARCHAR(20) COMMENT 'Google 전용 Phase D 상태머신 — NOT_REQUIRED/PENDING/RETRYING/COMPLETED/FAILED',
    `acknowledge_api_target`        VARCHAR(20) COMMENT 'Google 전용 워커 분기 — PRODUCTS / SUBSCRIPTIONS',
    `acknowledge_attempts`          INT NOT NULL DEFAULT 0,
    `next_acknowledge_attempt_at`   DATETIME(6),
    `acknowledged_at`               DATETIME(6),
    `last_acknowledge_error`        VARCHAR(500),
    `paid_at`                       DATETIME(6),
    `failed_at`                     DATETIME(6),
    `canceled_at`                   DATETIME(6),
    `created_at`                    DATETIME(6) NOT NULL,
    `updated_at`                    DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_payment_order_provider_order_id` (`provider`, `provider_order_id`),
    UNIQUE KEY `uk_payment_order_idempotency` (`application_id`, `user_id`, `idempotency_key`),
    -- Google INITIAL purchaseToken 중복 차단 (PRD §7.4 + R10/R11): kind='INITIAL'에만 적용.
    -- MySQL 8 functional index — kind='RENEWAL'이면 expression이 NULL → unique에서 NULL은 중복 허용
    -- 따라서 RENEWAL은 같은 token 여러 번 공존 가능. RENEWAL 중복은 (provider, provider_order_id) +
    -- payment_transaction의 (subscription_id, period_end, type) unique로 차단.
    UNIQUE KEY `uk_payment_order_google_initial_token` (
        `provider`,
        ((CASE WHEN `kind` = 'INITIAL' AND `provider_purchase_token` IS NOT NULL
              THEN `provider_purchase_token` END))
    ),
    KEY `idx_payment_order_subscription_kind` (`subscription_id`, `kind`, `created_at`),
    KEY `idx_payment_order_app_user_created` (`application_id`, `user_id`, `created_at`),
    KEY `idx_payment_order_status_created` (`status`, `created_at`),
    KEY `idx_payment_order_ack_worker` (`provider`, `acknowledge_status`, `next_acknowledge_attempt_at`),
    CONSTRAINT `fk_payment_order_subscription` FOREIGN KEY (`subscription_id`) REFERENCES `payment_subscription` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7.5 payment_transaction (append-only)
-- ============================================================
CREATE TABLE `payment_transaction`
(
    `id`                     VARCHAR(36) NOT NULL,
    `order_id`               VARCHAR(36) NOT NULL,
    `subscription_id`        VARCHAR(36),
    `type`                   VARCHAR(30) NOT NULL COMMENT 'AUTHORIZE / APPROVE / CANCEL / REFUND / RENEWAL / CHARGEBACK',
    `status`                 VARCHAR(30) NOT NULL,
    `provider`               VARCHAR(30) NOT NULL,
    `provider_payment_key`   VARCHAR(200) NOT NULL COMMENT '각 거래의 고유 Provider ID. Toss paymentKey / Apple transactionId / Google orderId (매 RENEWAL 새 값)',
    `period_start`           DATETIME(6),
    `period_end`             DATETIME(6),
    `amount`                 BIGINT NOT NULL,
    `currency`               VARCHAR(3) NOT NULL,
    `raw_payload_json`       JSON COMMENT 'P8 마스킹 후 원본 (감사용)',
    `processed_at`           DATETIME(6),
    `created_at`             DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_payment_transaction_provider_key` (`provider`, `provider_payment_key`),
    -- 같은 구독 + 같은 주기 + 같은 type 중복 차단 (P2 reconciliation 보정에서도 안전)
    UNIQUE KEY `uk_payment_transaction_subscription_period` (`subscription_id`, `period_end`, `type`),
    KEY `idx_payment_transaction_order_type_status` (`order_id`, `type`, `status`),
    KEY `idx_payment_transaction_subscription_created` (`subscription_id`, `created_at`),
    CONSTRAINT `fk_payment_transaction_order` FOREIGN KEY (`order_id`) REFERENCES `payment_order` (`id`),
    CONSTRAINT `fk_payment_transaction_subscription` FOREIGN KEY (`subscription_id`) REFERENCES `payment_subscription` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7.5b payment_refund (환불 ledger)
-- ============================================================
CREATE TABLE `payment_refund`
(
    `id`                  VARCHAR(36) NOT NULL,
    `order_id`            VARCHAR(36) NOT NULL,
    `subscription_id`     VARCHAR(36),
    `idempotency_key`     VARCHAR(100) NOT NULL COMMENT '클라이언트/Admin 재시도 안전 (P2)',
    `provider`            VARCHAR(30) NOT NULL,
    `provider_refund_id`  VARCHAR(200) COMMENT 'Provider 응답 ID. revoke 응답 body가 empty인 경우 NULL',
    `refund_type`         VARCHAR(30) NOT NULL COMMENT 'FULL / PARTIAL / PRORATED / CHARGEBACK',
    `status`              VARCHAR(30) NOT NULL,
    `amount`              BIGINT NOT NULL,
    `currency`            VARCHAR(3) NOT NULL,
    `reason_code`         VARCHAR(50) NOT NULL,
    `reason_detail`       VARCHAR(500),
    `revoke_mode`         VARCHAR(30) COMMENT 'IMMEDIATE / KEEP_UNTIL_PERIOD_END / SHORTEN_EXPIRES_AT / NO_CHANGE',
    `requested_by`        VARCHAR(100),
    `approved_by`         VARCHAR(100),
    `requested_at`        DATETIME(6) NOT NULL,
    `processed_at`        DATETIME(6),
    `last_error`          VARCHAR(500),
    `process_attempts`    INT NOT NULL DEFAULT 0,
    `raw_payload_json`    JSON,
    PRIMARY KEY (`id`),
    -- Provider event 중복 방지 (응답 ID 받은 경우)
    UNIQUE KEY `uk_payment_refund_provider_event` (`provider`, `provider_refund_id`),
    -- 사용자/Admin 재시도 안전
    UNIQUE KEY `uk_payment_refund_idempotency` (`order_id`, `idempotency_key`),
    KEY `idx_payment_refund_order_status` (`order_id`, `status`),
    KEY `idx_payment_refund_subscription_status` (`subscription_id`, `status`),
    KEY `idx_payment_refund_admin_queue` (`status`, `requested_at`),
    CONSTRAINT `fk_payment_refund_order` FOREIGN KEY (`order_id`) REFERENCES `payment_order` (`id`),
    CONSTRAINT `fk_payment_refund_subscription` FOREIGN KEY (`subscription_id`) REFERENCES `payment_subscription` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7.7 entitlement_grant (append-only, P8)
-- ============================================================
CREATE TABLE `entitlement_grant`
(
    `id`                VARCHAR(36) NOT NULL,
    `application_id`    VARCHAR(36) NOT NULL,
    `user_id`           VARCHAR(36) NOT NULL,
    `entitlement_code`  VARCHAR(100) NOT NULL,
    `source_type`       VARCHAR(30) NOT NULL COMMENT 'ORDER / SUBSCRIPTION / ADMIN_GRANT',
    `source_id`         VARCHAR(36) NOT NULL,
    `starts_at`         DATETIME(6) NOT NULL,
    `expires_at`        DATETIME(6) COMMENT 'NULL = 영구',
    `revoked_at`        DATETIME(6) COMMENT 'set 후 unset 금지',
    `revoked_reason`    VARCHAR(200),
    `created_at`        DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_entitlement_grant_lookup` (`application_id`, `user_id`, `entitlement_code`, `expires_at`),
    KEY `idx_entitlement_grant_source` (`source_type`, `source_id`),
    KEY `idx_entitlement_grant_revoked` (`revoked_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7.8 payment_webhook_event
-- ============================================================
CREATE TABLE `payment_webhook_event`
(
    `id`                 VARCHAR(36) NOT NULL,
    `provider`           VARCHAR(30) NOT NULL,
    `provider_event_id`  VARCHAR(200) NOT NULL,
    `event_type`         VARCHAR(100) NOT NULL,
    `signature_valid`    BOOLEAN NOT NULL,
    `processed`          BOOLEAN NOT NULL DEFAULT FALSE,
    `process_attempts`   INT NOT NULL DEFAULT 0,
    `last_error`         VARCHAR(500),
    `raw_payload_json`   JSON NOT NULL,
    `received_at`        DATETIME(6) NOT NULL,
    `processed_at`       DATETIME(6),
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_payment_webhook_event_provider_event` (`provider`, `provider_event_id`),
    KEY `idx_payment_webhook_event_processed` (`processed`, `received_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7.9 payment_outbox (★ P3)
-- ============================================================
CREATE TABLE `payment_outbox`
(
    `id`                  VARCHAR(36) NOT NULL,
    `aggregate_type`      VARCHAR(50) NOT NULL,
    `aggregate_id`        VARCHAR(36) NOT NULL,
    `event_type`          VARCHAR(100) NOT NULL,
    `payload_json`        JSON NOT NULL,
    `status`              VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    `published_at`        DATETIME(6),
    `attempts`            INT NOT NULL DEFAULT 0,
    `next_attempt_at`     DATETIME(6),
    `created_at`          DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_payment_outbox_worker` (`status`, `next_attempt_at`),
    KEY `idx_payment_outbox_aggregate` (`aggregate_type`, `aggregate_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7.10 payment_audit_log (★ P8 append-only)
-- ============================================================
CREATE TABLE `payment_audit_log`
(
    `id`              VARCHAR(36) NOT NULL,
    `aggregate_type`  VARCHAR(50) NOT NULL,
    `aggregate_id`    VARCHAR(36) NOT NULL,
    `action`          VARCHAR(100) NOT NULL,
    `actor_type`      VARCHAR(20) NOT NULL COMMENT 'USER / SYSTEM / ADMIN / WEBHOOK / RECONCILER',
    `actor_id`        VARCHAR(100),
    `before_json`     JSON,
    `after_json`      JSON,
    `metadata_json`   JSON,
    `occurred_at`     DATETIME(6) NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_payment_audit_log_aggregate` (`aggregate_type`, `aggregate_id`, `occurred_at`),
    KEY `idx_payment_audit_log_actor` (`actor_type`, `actor_id`, `occurred_at`),
    KEY `idx_payment_audit_log_occurred` (`occurred_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7.11 reconciliation_run (★ P9)
-- ============================================================
CREATE TABLE `reconciliation_run`
(
    `id`                          VARCHAR(36) NOT NULL,
    `provider`                    VARCHAR(30) NOT NULL COMMENT 'TOSS / APPLE_IAP / GOOGLE_PLAY / ALL',
    `scope`                       VARCHAR(50) NOT NULL,
    `started_at`                  DATETIME(6) NOT NULL,
    `finished_at`                 DATETIME(6),
    `total_checked`               INT NOT NULL DEFAULT 0,
    `mismatches_found`            INT NOT NULL DEFAULT 0,
    `mismatches_resolved`         INT NOT NULL DEFAULT 0,
    `mismatches_pending_manual`   INT NOT NULL DEFAULT 0,
    `report_json`                 JSON,
    `status`                      VARCHAR(20) NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_reconciliation_run_started` (`started_at`),
    KEY `idx_reconciliation_run_provider_scope` (`provider`, `scope`, `started_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
