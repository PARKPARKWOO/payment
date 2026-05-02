# Payment Service

플랫폼 통합 결제 서비스. PRD: [`prd/platform/payment-service.md`](../prd/platform/payment-service.md).

## 1차 적용

- BBR (`mobile/barbellrobot-app/`, `health/barbellrobot-backend/`)
- Mirror-View (`mirror-view-app/`, `mirror-view-backend/`, `mirror-view/front-web/`)

## v1 결제 채널

- **웹**: Toss Payments
- **iOS**: Apple StoreKit 2 (Auto-Renewable / Non-Renewing / Non-Consumable)
- **Android**: Google Play Billing v6+ (SUBS / SUBS_PREPAID / INAPP)

## 모듈 구조

```
payment/
├── domain/          # 순수 비즈니스 로직 (Money, State Machine, Extend rules)
├── application/     # 유스케이스 (verify, confirm, refund 등)
├── infrastructure/  # JPA, Redis, Kafka, Provider HTTP clients, Flyway
└── api/             # REST + gRPC 진입점
```

## 정합성 9대 원칙 (PRD §2.5)

P1 SSOT · P2 Idempotency · P3 Atomicity & Outbox · P4 Money Math · P5 Time Handling
P6 State Machine · P7 Concurrency · P8 Audit & Immutability · P9 Reconciliation

## TDD 정책

- **핵심 비즈니스 로직 (domain)**: TDD 필수 + 의미 있는 커버리지
  - Money 값 객체 (P4)
  - Order/Subscription 상태머신 (P6)
  - Apple NRS extend 잔여 기간 누적
  - Entitlement 권한 판정
  - Idempotency unique 강제
  - Outbox atomic 처리
- **Provider 어댑터**: 통합 테스트 (sandbox/test track)
- **Boilerplate (DTO, Spring config 등)**: 테스트 X

## 개발

```bash
./gradlew build           # 전체 빌드 + 테스트
./gradlew :domain:test    # 도메인 테스트만
./gradlew :api:bootRun    # API 서비스 로컬 실행
```

## 배포

추후 `payment.platformholder.site` 도메인으로 Gateway 라우팅.
