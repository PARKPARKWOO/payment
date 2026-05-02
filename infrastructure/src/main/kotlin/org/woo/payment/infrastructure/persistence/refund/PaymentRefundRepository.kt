package org.woo.payment.infrastructure.persistence.refund

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface PaymentRefundRepository : JpaRepository<PaymentRefundEntity, String> {

    /** P2 사용자/Admin 재시도 안전. */
    fun findByOrderIdAndIdempotencyKey(orderId: String, idempotencyKey: String): PaymentRefundEntity?

    /** Provider event 중복 방지. */
    fun findByProviderAndProviderRefundId(provider: String, providerRefundId: String): PaymentRefundEntity?

    /** Open refund 매칭 — 같은 (order, type, amount)에 진행 중/성공 환불이 있는지. */
    @Query(
        """
        SELECT r FROM PaymentRefundEntity r
        WHERE r.orderId = :orderId
          AND r.refundType = :refundType
          AND r.amount = :amount
          AND r.status IN ('REQUESTED', 'PROCESSING', 'SUCCEEDED')
        """,
    )
    fun findOpenRefund(
        @Param("orderId") orderId: String,
        @Param("refundType") refundType: String,
        @Param("amount") amount: Long,
    ): PaymentRefundEntity?

    fun findAllByOrderId(orderId: String): List<PaymentRefundEntity>

    /** Admin 처리 큐 — REQUESTED 순. */
    fun findAllByStatusOrderByRequestedAtAsc(status: String): List<PaymentRefundEntity>
}
