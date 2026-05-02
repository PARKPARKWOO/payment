package org.woo.payment.infrastructure.persistence.subscription

import jakarta.persistence.LockModeType
import org.platformholder.payment.domain.subscription.SubscriptionStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant

interface PaymentSubscriptionRepository : JpaRepository<PaymentSubscriptionEntity, String> {

    fun findByProviderAndProviderSubscriptionId(
        provider: String,
        providerSubscriptionId: String,
    ): PaymentSubscriptionEntity?

    /**
     * NRS/SUBS_PREPAID extend 시 active 매칭 (PRD §6.3 Phase A).
     */
    fun findByApplicationIdAndUserIdAndProductIdAndStatus(
        applicationId: String,
        userId: String,
        productId: String,
        status: SubscriptionStatus,
    ): PaymentSubscriptionEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM PaymentSubscriptionEntity s WHERE s.id = :id")
    fun findByIdForUpdate(@Param("id") id: String): PaymentSubscriptionEntity?

    /** RenewalGapDetector 폴링 — 갱신 기한 지났는데 ACTIVE인 자동갱신 SUBS만 (Phase 2). */
    @Query(
        """
        SELECT s FROM PaymentSubscriptionEntity s
        WHERE s.status = 'ACTIVE'
          AND s.expectedNextRenewalAt < :now
          AND s.provider = :provider
        """,
    )
    fun findOverdueRenewals(
        @Param("provider") provider: String,
        @Param("now") now: Instant,
    ): List<PaymentSubscriptionEntity>

    /** GRACE 만료 detection. */
    @Query(
        """
        SELECT s FROM PaymentSubscriptionEntity s
        WHERE s.status = 'GRACE'
          AND s.graceExpiresAt <= :now
        """,
    )
    fun findExpiredGracePeriod(@Param("now") now: Instant): List<PaymentSubscriptionEntity>
}
