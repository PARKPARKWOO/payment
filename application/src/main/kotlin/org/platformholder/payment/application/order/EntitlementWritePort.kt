package org.platformholder.payment.application.order

import java.time.Instant

/**
 * Entitlement grant 발급 port — Phase C에서 호출.
 *
 * append-only — 갱신은 새 grant insert + 옛 grant revoked_at 마킹 (별도 메서드).
 */
interface EntitlementWritePort {
    fun insertGrant(grant: NewEntitlementGrant)
}

data class NewEntitlementGrant(
    val id: String,
    val applicationId: String,
    val userId: String,
    val entitlementCode: String,
    val sourceType: String,    // ORDER / SUBSCRIPTION / ADMIN_GRANT
    val sourceId: String,
    val startsAt: Instant,
    val expiresAt: Instant?,
    val createdAt: Instant,
)
