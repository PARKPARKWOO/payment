package org.platformholder.payment.application.order

/**
 * Phase A/C 짧은 DB 트랜잭션 경계.
 *
 * UseCase는 외부 호출(P3) 사이의 짧은 TX 블록을 [run]으로 감싼다. 인프라가 Spring `@Transactional`
 * 또는 동등 메커니즘으로 구현. 단위 테스트에서는 람다를 그대로 실행하는 fake로 주입.
 */
interface TransactionRunner {
    fun <T> run(block: () -> T): T

    companion object {
        /** 단위 테스트·로컬용 — TX 없이 람다 그대로 실행. */
        fun noop(): TransactionRunner = object : TransactionRunner {
            override fun <T> run(block: () -> T): T = block()
        }
    }
}
