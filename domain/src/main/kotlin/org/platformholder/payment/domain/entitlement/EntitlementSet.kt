package org.platformholder.payment.domain.entitlement

import java.time.Instant

/**
 * 단일 (applicationId, userId)에 속한 grant 집합.
 *
 * 다른 application/user는 별도 [EntitlementSet]을 만든다 — (app, user, code) 독립성은 caller 책임.
 *
 * 권한 판정 규칙 (§4.3):
 *  - 같은 entitlementCode의 여러 grant 중 하나라도 active면 권한 있음 (OR)
 *  - 영구 grant(expires_at=NULL)가 있으면 [maxExpiresAt]은 null (영구 우선)
 */
class EntitlementSet(
    private val grants: List<EntitlementGrant>,
) {

    fun has(entitlementCode: String, at: Instant): Boolean =
        grants.any { it.entitlementCode == entitlementCode && it.isActiveAt(at) }

    /**
     * 해당 코드의 active grant 중 만료일 최댓값. 영구가 1건이라도 있으면 null.
     * active grant가 없으면 null.
     */
    fun maxExpiresAt(entitlementCode: String, at: Instant): Instant? {
        val active = grants.filter { it.entitlementCode == entitlementCode && it.isActiveAt(at) }
        if (active.isEmpty()) return null
        if (active.any { it.expiresAt == null }) return null // 영구 우선
        return active.maxOf { it.expiresAt!! }
    }
}
