package org.woo.payment.infrastructure.persistence.entitlement

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * §7.7 entitlement_grant (append-only, P8).
 *
 * UPDATE는 revoked_at·revoked_reason set만 허용 (set 후 unset 금지).
 * 새 grant는 새 row insert.
 */
@Entity
@Table(name = "entitlement_grant")
class EntitlementGrantEntity(
    @Id @Column(name = "id", length = 36)
    val id: String,

    @Column(name = "application_id", length = 36, nullable = false)
    val applicationId: String,

    @Column(name = "user_id", length = 36, nullable = false)
    val userId: String,

    @Column(name = "entitlement_code", length = 100, nullable = false)
    val entitlementCode: String, // REMOVE_ADS / BBR_PLUS / MV_PLUS

    @Column(name = "source_type", length = 30, nullable = false)
    val sourceType: String, // ORDER / SUBSCRIPTION / ADMIN_GRANT

    @Column(name = "source_id", length = 36, nullable = false)
    val sourceId: String,

    @Column(name = "starts_at", nullable = false)
    val startsAt: Instant,

    @Column(name = "expires_at")
    val expiresAt: Instant? = null, // NULL = 영구 (NON_CONSUMABLE)

    @Column(name = "revoked_at")
    var revokedAt: Instant? = null,

    @Column(name = "revoked_reason", length = 200)
    var revokedReason: String? = null,
    // REFUND / CHARGEBACK / ADMIN_REVOKE / SUBSCRIPTION_EXPIRED / EXTENDED_BY_NEW_PURCHASE 등

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,
)
