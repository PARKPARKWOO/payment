package org.platformholder.payment.domain.entitlement

import java.time.Instant

/**
 * 단일 entitlement grant. (PRD §7.7)
 *
 * append-only — `revoked_at`만 set 가능, unset 금지. Source 단위로 발급되며 (applicationId,
 * userId, entitlementCode) 단위로 [EntitlementSet]에서 OR 합쳐 판정한다.
 */
data class EntitlementGrant(
    val entitlementCode: String,
    val startsAt: Instant,
    val expiresAt: Instant?,
    val revokedAt: Instant? = null,
) {

    /**
     * §4.3 active 판정 (AND):
     *  1. revoked_at IS NULL
     *  2. starts_at <= at
     *  3. expires_at IS NULL OR expires_at > at
     */
    fun isActiveAt(at: Instant): Boolean {
        if (revokedAt != null) return false
        if (startsAt > at) return false
        if (expiresAt != null && expiresAt <= at) return false
        return true
    }
}
