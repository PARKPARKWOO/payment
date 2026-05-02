package org.woo.payment.infrastructure.persistence.reconciliation

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * §7.11 reconciliation_run — Reconciler 실행 1건당 1 row (P9).
 *
 * 매일 04:00 KST cron으로 TossOrderReconciler / AppleNRSReconciler / GoogleVoidedPurchasesReconciler /
 * IAPWebhookGapDetector / OrphanedEntitlementCleaner 실행 → 결과 기록 + 불일치 alert.
 */
@Entity
@Table(name = "reconciliation_run")
class ReconciliationRunEntity(
    @Id @Column(name = "id", length = 36)
    val id: String,

    @Column(name = "provider", length = 30, nullable = false)
    val provider: String, // TOSS / APPLE_IAP / GOOGLE_PLAY / ALL

    @Column(name = "scope", length = 50, nullable = false)
    val scope: String,
    // ORDER_24H / SUBSCRIPTION_RENEWAL_CHECK / WEBHOOK_GAP / VOIDED_PURCHASES 등

    @Column(name = "started_at", nullable = false)
    val startedAt: Instant,

    @Column(name = "finished_at")
    var finishedAt: Instant? = null,

    @Column(name = "total_checked", nullable = false)
    var totalChecked: Int = 0,

    @Column(name = "mismatches_found", nullable = false)
    var mismatchesFound: Int = 0,

    @Column(name = "mismatches_resolved", nullable = false)
    var mismatchesResolved: Int = 0,

    @Column(name = "mismatches_pending_manual", nullable = false)
    var mismatchesPendingManual: Int = 0,

    @Column(name = "report_json", columnDefinition = "json")
    var reportJson: String? = null,

    @Column(name = "status", length = 20, nullable = false)
    var status: String, // RUNNING / SUCCESS / FAILED
)
