package org.platformholder.payment.domain.audit

enum class ActorType {
    USER,        // 사용자 직접 액션 (confirm, refund-requests 등). actor_id = userId
    ADMIN,       // Backoffice 운영자. actor_id = adminId
    SYSTEM,      // 자동 처리 (스케줄러, outbox worker 등)
    WEBHOOK,     // Provider webhook (Toss / Apple S2N / Google RTDN)
    RECONCILER,  // 정기 대조 작업
    ;

    fun requiresActorId(): Boolean = this == USER || this == ADMIN
}
