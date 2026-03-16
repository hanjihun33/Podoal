# High Traffic Ticketing Backend Architecture

## 1. 문서 목적

이 문서는 Podoal을 실시간 티켓팅 백엔드 관점에서 어떻게 설계하고, 어떤 지표로 검증할지 정리한 목표 아키텍처 문서다.

핵심은 UI 실시간성 자체가 아니라 다음을 보장하는 것이다.

- 같은 좌석을 두 명에게 판매하지 않는다.
- 오픈 직후 급증 트래픽을 제어한다.
- 재시도와 부분 장애 상황에서도 상태가 꼬이지 않는다.
- 장애 이후에도 복구 가능한 상태 모델과 운영 지표를 갖는다.

## 2. 설계 원칙

- Admission control을 먼저 둔다. 모든 사용자를 바로 예약 API로 보내지 않는다.
- 최종 정합성은 PostgreSQL이 보장한다.
- 결제 완료까지 긴 DB 트랜잭션을 유지하지 않는다.
- 모든 쓰기 API는 재시도 가능해야 한다.
- 운영 중 상태를 설명할 수 있는 메트릭과 로그를 남긴다.

## 3. 목표 기술 스택

- Application: Spring Boot
- Primary DB: PostgreSQL
- Queue and fast state: Redis
- Server push: SSE
- Load test: k6
- Observability: Prometheus, OpenTelemetry

## 4. 상위 구조

```text
Client
  -> Admission API
  -> Queue Token 발급 및 검증
  -> Reservation API
  -> SSE 구독

Spring Boot
  -> Redis: 대기열, rate limit, 짧은 TTL 상태
  -> PostgreSQL: 좌석, hold, reservation, idempotency
  -> SSE endpoint: 순번 갱신, 입장 가능 알림, 잔여 좌석 변화 알림
  -> Metrics/Tracing: Prometheus, OpenTelemetry
```

## 5. 핵심 시나리오

### 5.1 오픈 직전과 직후

1. 사용자는 먼저 admission API에 진입한다.
2. 서버는 Redis 기반 대기열 또는 rate limit 정책으로 즉시 입장 가능 여부를 판단한다.
3. 입장 가능한 사용자는 짧은 TTL의 queue token을 발급받는다.
4. 사용자는 SSE로 자신의 순번, 예상 대기 상태, 입장 가능 여부를 받는다.
5. reservation API는 queue token이 유효한 사용자만 통과시킨다.

### 5.2 좌석 선점

1. 클라이언트는 특정 좌석을 선택한다.
2. 서버는 PostgreSQL 트랜잭션 안에서 좌석 상태를 검사한다.
3. 좌석이 `AVAILABLE`이면 `HELD`로 바꾸고 만료 시각을 기록한다.
4. 결제가 아직 끝나지 않았더라도 긴 row lock은 유지하지 않는다.
5. hold TTL 안에 확정이 오지 않으면 `EXPIRED`로 전환하고 좌석을 복구한다.

### 5.3 예약 확정

1. 클라이언트는 결제 완료 후 hold confirm API를 호출한다.
2. 서버는 hold 상태, 만료 여부, 좌석 소유 일치를 다시 검증한다.
3. 유효한 hold만 `CONFIRMED`로 전환하고 좌석을 최종 판매 상태로 반영한다.
4. 같은 요청이 여러 번 와도 idempotency key 기준으로 한 번만 처리한다.

## 6. 대기열과 입장 제어

### 6.1 목표

- 오픈 직후 모든 사용자가 예약 DB에 직접 몰리지 않게 한다.
- 순간적인 폭주를 admission layer에서 흡수한다.
- 예약 API는 허용된 양만 안정적으로 처리한다.

### 6.2 설계

- Redis sorted set 또는 list 기반 대기열을 둔다.
- 사용자별 queue token을 발급하고 TTL을 둔다.
- reservation API 진입 전 token 검증 미들웨어를 둔다.
- 초당 허용량을 넘는 호출은 `429 Too Many Requests`로 반환한다.
- `Retry-After` 또는 재시도 지침을 함께 준다.

### 6.3 포트폴리오 포인트

- 단순 autoscaling이 아니라 admission control로 과부하를 예방했다.
- 예약 API 앞단에서 유입량을 평탄화해 DB 경쟁을 줄였다.
- queue token 검증으로 비정상 우회 요청을 차단했다.

## 7. 좌석 상태 머신

좌석의 핵심 상태는 다음과 같이 둔다.

```text
AVAILABLE -> HELD -> CONFIRMED
AVAILABLE -> HELD -> EXPIRED
AVAILABLE -> HELD -> CANCELED
```

### 7.1 상태 의미

- `AVAILABLE`: 누구나 선점 가능한 상태
- `HELD`: 특정 사용자가 짧게 점유한 상태
- `CONFIRMED`: 결제 확정 후 최종 판매 완료 상태
- `EXPIRED`: hold TTL 만료로 자동 해제된 상태
- `CANCELED`: 사용자 취소 또는 결제 실패 후 해제된 상태

### 7.2 중요한 규칙

- `CONFIRMED` 좌석은 다시 `AVAILABLE`로 되돌리지 않는다.
- `HELD`는 반드시 만료 시각을 가진다.
- 좌석 상태 변경은 PostgreSQL 트랜잭션 안에서 수행한다.
- 최종 중복 예매 방지는 애플리케이션 로직이 아니라 DB 정합성으로 마무리한다.

## 8. PostgreSQL 중심 정합성 설계

### 8.1 왜 PostgreSQL인가

- 예약과 결제 확정은 결국 강한 정합성이 필요하다.
- 좌석 한 장을 두 명에게 주지 않는 최종 보장은 Redis가 아니라 관계형 DB가 맡아야 한다.
- 트랜잭션, row lock, unique constraint, index 설계가 핵심이다.

### 8.2 권장 테이블

#### `event_seat`

- `seat_id` PK
- `event_id`
- `section`
- `row_label`
- `seat_number`
- `status`
- `hold_id`
- `hold_expires_at`
- `version`

#### `seat_hold`

- `hold_id` PK
- `event_id`
- `user_id`
- `status`
- `expires_at`
- `idempotency_key`
- `created_at`
- `updated_at`

#### `reservation`

- `reservation_id` PK
- `hold_id` UNIQUE
- `event_id`
- `user_id`
- `status`
- `confirmed_at`

#### `idempotency_record`

- `idempotency_key`
- `request_scope`
- `resource_id`
- `response_hash`
- `created_at`

### 8.3 좌석 선점 전략

- 좌석 선점 시 요청 seat ids를 정렬해 잠금 순서를 고정한다.
- 대상 좌석을 짧게 잠그고 상태를 확인한다.
- 이미 `HELD`이고 아직 만료되지 않았으면 즉시 실패한다.
- 만료된 hold라면 같은 트랜잭션에서 정리 후 다시 선점 가능하게 만든다.
- 트랜잭션은 seat state 갱신과 hold 생성까지만 짧게 끝낸다.

## 9. 긴 트랜잭션 회피

가장 피해야 하는 것은 결제가 끝날 때까지 DB row lock을 오래 잡고 있는 구조다.

권장 방식은 다음과 같다.

- 선점 API에서는 짧은 트랜잭션으로 `HELD`와 `hold_expires_at`만 기록한다.
- 결제는 DB lock 밖에서 진행한다.
- 확정 API에서 hold 유효성을 다시 검증하고 최종 반영한다.
- 만료 워커가 주기적으로 `EXPIRED` hold를 정리한다.

이 방식의 장점은 다음과 같다.

- 락 경합 시간이 짧아진다.
- 동시 사용자 수가 많아져도 데드락 위험을 줄일 수 있다.
- 결제 대기 시간이 길어져도 DB connection이 오래 묶이지 않는다.

## 10. 재시도 안전성

### 10.1 왜 필요한가

- 사용자는 버튼을 여러 번 누를 수 있다.
- 클라이언트는 타임아웃 후 자동 재시도할 수 있다.
- 네트워크 단절 후 같은 요청이 다시 들어올 수 있다.

### 10.2 적용 대상

- 좌석 hold 생성 API
- hold confirm API
- 결제 승인 반영 API

### 10.3 설계 원칙

- 각 쓰기 요청은 idempotency key를 받는다.
- 같은 key와 같은 scope의 요청은 동일 결과를 돌려준다.
- 이미 성공한 요청이면 중복 처리하지 않는다.
- 부분 실패가 났더라도 최종 상태를 기준으로 재응답할 수 있어야 한다.

### 10.4 포트폴리오 포인트

- 재시도 가능한 API로 사용자 중복 클릭과 네트워크 재전송을 안전하게 흡수했다.
- 중복 결제와 중복 확정을 idempotency key 기반으로 차단했다.

## 11. 만료 처리와 복구

### 11.1 만료 워커

- 주기적으로 `HELD`이면서 `expires_at <= now()`인 hold를 조회한다.
- 만료 대상을 배치 단위로 처리한다.
- 연관 좌석을 `AVAILABLE`로 복구하고 hold는 `EXPIRED`로 바꾼다.

### 11.2 복구 전략

- 애플리케이션 재기동 후에도 PostgreSQL 기준으로 상태를 복원할 수 있어야 한다.
- Redis 대기열 정보가 일부 유실돼도 예약 정합성 자체는 깨지지 않아야 한다.
- 운영자는 특정 hold, reservation, seat 상태를 기준으로 수동 복구할 수 있어야 한다.

## 12. SSE 사용 원칙

Podoal에서 실시간 통신의 1차 목적은 양방향 채팅이 아니라 서버에서 클라이언트로 상태를 전달하는 것이다.

우선 SSE를 적용하는 범위는 다음과 같다.

- 대기열 순번 갱신
- 입장 가능 알림
- 잔여 좌석 수 변화 알림
- hold 만료 임박 알림

WebSocket은 아래 조건이 생길 때만 검토한다.

- 클라이언트에서 서버로 고빈도 이벤트를 지속 전송해야 한다.
- 동일 연결에서 복수 종류의 양방향 상호작용이 필요하다.

## 13. 관측성

### 13.1 핵심 메트릭

- queue depth
- admission pass rate
- reservation success rate
- reservation conflict rate
- hold timeout count
- deadlock retry count
- p50, p95, p99 latency
- overbooking count

### 13.2 핵심 로그 필드

- `traceId`
- `userId`
- `eventId`
- `seatIds`
- `holdId`
- `reservationId`
- `idempotencyKey`
- `queueToken`

### 13.3 트레이싱 대상

- admission API
- hold 생성
- hold 확정
- 만료 워커
- SSE publish path

## 14. 부하 테스트 계획

### 14.1 목적

- 구현 여부가 아니라 한계와 병목을 수치로 설명할 수 있게 한다.
- 동시 접속 상황에서 overbooking 0건을 검증한다.
- 병목이 admission, Redis, DB, 애플리케이션 어디인지 확인한다.

### 14.2 도구

- k6

### 14.3 주요 시나리오

- 오픈 직후 동시 접속 폭주
- 동일 좌석에 대한 동시 선점 경쟁
- hold TTL 만료 직전 확정 요청
- 네트워크 타임아웃 후 confirm 재시도
- admission token 없이 API 우회 시도

### 14.4 반드시 남길 결과

- 동시 사용자 수
- 초당 요청 수
- p95 latency
- 에러율
- conflict rate
- hold timeout count
- deadlock retry count
- overbooking 0건 여부

## 15. 구현 우선순위

1. PostgreSQL 기준 좌석 상태 머신과 hold TTL 설계 확정
2. reservation write API에 idempotency key 적용
3. Redis 기반 admission control과 queue token 도입
4. hold expiration worker 구현
5. SSE로 순번 및 상태 알림 추가
6. Prometheus, OpenTelemetry 계측 추가
7. k6 부하 테스트 시나리오 작성 및 병목 개선

## 16. 면접/포트폴리오에서 강조할 문장

- Redis 기반 대기열과 API throttling으로 오픈 직후 급증 트래픽을 제어했다.
- 좌석 상태 머신과 PostgreSQL 트랜잭션, 제약 조건으로 중복 예매를 방지했다.
- 결제 대기 동안 DB lock을 오래 잡지 않고 TTL 기반 선점 만료를 설계했다.
- 예약 확정 API에 idempotency key를 적용해 중복 결제와 중복 확정을 막았다.
- k6 부하 테스트로 동시 접속 시나리오를 검증하고 p95 latency, 에러율, overbooking 0건 여부를 측정했다.

## 17. 현재 코드베이스와의 연결 포인트

현재 코드베이스는 이미 좌석 hold, confirm, cancel, expiration의 기초 구조를 가지고 있다.

다음 단계는 아래 순서가 적절하다.

- DB를 PostgreSQL 기준으로 재정렬한다.
- admission control과 queue token을 앞단에 추가한다.
- confirm 경로에 더 강한 idempotency 모델을 넣는다.
- 메트릭과 부하 테스트 결과를 문서화한다.

이 문서는 향후 구현과 검증의 기준선으로 사용한다.
