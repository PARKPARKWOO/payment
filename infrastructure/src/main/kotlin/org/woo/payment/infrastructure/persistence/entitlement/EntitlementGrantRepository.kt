package org.woo.payment.infrastructure.persistence.entitlement

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant

interface EntitlementGrantRepository : JpaRepository<EntitlementGrantEntity, String> {

    /**
     * §4.3 권한 active 조회 — (app, user, code) 단위 OR 규칙.
     * revoked_at IS NULL AND starts_at <= now AND (expires_at IS NULL OR expires_at > now)
     */
    @Query(
        """
        SELECT g FROM EntitlementGrantEntity g
        WHERE g.applicationId = :applicationId
          AND g.userId = :userId
          AND g.entitlementCode = :code
          AND g.revokedAt IS NULL
          AND g.startsAt <= :now
          AND (g.expiresAt IS NULL OR g.expiresAt > :now)
        """,
    )
    fun findActiveGrants(
        @Param("applicationId") applicationId: String,
        @Param("userId") userId: String,
        @Param("code") code: String,
        @Param("now") now: Instant,
    ): List<EntitlementGrantEntity>

    /** 사용자의 모든 active 권한 (entitlements/me 응답용). */
    @Query(
        """
        SELECT g FROM EntitlementGrantEntity g
        WHERE g.applicationId = :applicationId
          AND g.userId = :userId
          AND g.revokedAt IS NULL
          AND g.startsAt <= :now
          AND (g.expiresAt IS NULL OR g.expiresAt > :now)
        """,
    )
    fun findAllActiveByUser(
        @Param("applicationId") applicationId: String,
        @Param("userId") userId: String,
        @Param("now") now: Instant,
    ): List<EntitlementGrantEntity>

    /** 환불 시 source order/subscription의 grant를 찾아 revoke. */
    fun findAllBySourceTypeAndSourceId(sourceType: String, sourceId: String): List<EntitlementGrantEntity>
}
