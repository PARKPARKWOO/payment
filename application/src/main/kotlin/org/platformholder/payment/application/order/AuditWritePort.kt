package org.platformholder.payment.application.order

import org.platformholder.payment.domain.audit.AuditEntry

/**
 * P8 audit_log append. UseCase가 Phase A/C에서 호출.
 */
interface AuditWritePort {
    fun append(entry: AuditEntry)
}
