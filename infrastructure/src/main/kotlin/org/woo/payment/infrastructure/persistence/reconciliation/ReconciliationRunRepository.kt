package org.woo.payment.infrastructure.persistence.reconciliation

import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant

interface ReconciliationRunRepository : JpaRepository<ReconciliationRunEntity, String> {

    fun findFirstByProviderAndScopeOrderByStartedAtDesc(
        provider: String,
        scope: String,
    ): ReconciliationRunEntity?

    fun findAllByStartedAtAfterOrderByStartedAtDesc(after: Instant): List<ReconciliationRunEntity>
}
