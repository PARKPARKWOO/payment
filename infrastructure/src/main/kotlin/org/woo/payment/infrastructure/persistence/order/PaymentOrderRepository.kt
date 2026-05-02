package org.woo.payment.infrastructure.persistence.order

import jakarta.persistence.LockModeType
import org.platformholder.payment.domain.order.OrderStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant

interface PaymentOrderRepository : JpaRepository<PaymentOrderEntity, String> {

    /** P2 idempotency key 조회 — 중복 요청 시 기존 row 반환. */
    fun findByApplicationIdAndUserIdAndIdempotencyKey(
        applicationId: String,
        userId: String,
        idempotencyKey: String,
    ): PaymentOrderEntity?

    /** P2 provider_order_id 조회 — Toss confirm/Webhook race 시 사용. */
    fun findByProviderAndProviderOrderId(provider: String, providerOrderId: String): PaymentOrderEntity?

    /** Google INITIAL purchaseToken 조회 (kind='INITIAL'만). */
    fun findByProviderAndProviderPurchaseTokenAndKind(
        provider: String,
        providerPurchaseToken: String,
        kind: String,
    ): PaymentOrderEntity?

    /** P7 SELECT FOR UPDATE — 3-phase Phase A/C에서 row lock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PaymentOrderEntity o WHERE o.id = :id")
    fun findByIdForUpdate(@Param("id") id: String): PaymentOrderEntity?

    /** Reconciler 폴링 — status별 24h 윈도우. */
    fun findAllByStatusAndCreatedAtAfter(status: OrderStatus, after: Instant): List<PaymentOrderEntity>

    /** Google AcknowledgeRetryWorker 폴링. */
    @Query(
        """
        SELECT o FROM PaymentOrderEntity o
        WHERE o.provider = :provider
          AND o.acknowledgeStatus = 'RETRYING'
          AND (o.nextAcknowledgeAttemptAt IS NULL OR o.nextAcknowledgeAttemptAt <= :now)
        """,
    )
    fun findReadyForAcknowledgeRetry(
        @Param("provider") provider: String,
        @Param("now") now: Instant,
    ): List<PaymentOrderEntity>
}
