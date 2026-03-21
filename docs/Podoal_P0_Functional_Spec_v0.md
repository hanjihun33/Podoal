# Podoal P0 기능 명세 초안 v0

## 문서 정보
- 작성일: 2026-03-21
- 기준 문서:
  - `docs/Podoal_PRD_v1.0.md`
  - `docs/Podoal_P0_API_Contract_v0.md`
  - `docs/api/openapi.yaml`
  - `docs/architecture/seat-hold-concurrency-policy.md`
  - `docs/architecture/high-traffic-ticketing-architecture.md`
- 상태: Draft v0
- 목적: Podoal P0 범위에서 무엇을 어떤 순서로 구현해야 하는지, 어떤 상태 전이와 사용자 경험을 우선해야 하는지, 어떤 항목이 이미 확정이고 어떤 항목이 아직 초안인지 한 문서에서 읽을 수 있게 정리한다.

## 요구사항 확인

| 항목 | 이번 문서 기준 |
| --- | --- |
| expected behavior | API 필드표를 반복해서 읽지 않아도 P0 범위의 핵심 사용자 흐름, 상태 전이, 구현 우선순위, 포함/제외 범위를 이해할 수 있어야 한다. |
| exact scope | `admission / queue`, `events / seats`, `seat hold`, `reservation confirm / cancel / expire`, `frontend 상태 UX`, `운영/관측 기본 기준`을 다룬다. |
| contract changes | 이 문서는 기능 명세 초안이며 직접 구현 코드를 바꾸지 않는다. 세부 요청/응답 필드는 `docs/Podoal_P0_API_Contract_v0.md`와 `docs/api/openapi.yaml`을 따른다. |
| security impact | admission / queue 자격 검증, Idempotency-Key, stale state 방지, 예약 API 서버 재검증을 기본 전제로 둔다. |
| non-functional impact | 좌석 이중 판매 방지, 만료 정리, 멱등성, 짧은 트랜잭션, Redis/PostgreSQL 책임 분리가 P0의 핵심 비기능 요구사항이다. |

## 범위

### 포함
- admission / queue 진입 흐름
- 공연 목록 조회
- 공연 좌석 상태 조회
- 좌석 선택과 hold 생성
- hold confirm / cancel / expire
- 프론트의 waiting / active hold / expired / sold out / error / success 상태
- 최소 운영 지표와 복구 관점

### 제외
- 굿즈 재고 예약과 주문 생성
- 외부 결제 게이트웨이 연동
- webhook 처리
- 환불/정산 자동화
- 관리자 콘솔 전체
- SSE, Prometheus, OpenTelemetry의 상세 구현

## 기능 상태 표기
- `P0-확정`: 현재 PRD, API 계약, architecture 문서 기준으로 바로 구현 기준으로 삼기 쉬운 항목
- `P0-초안`: P0에 포함하지만 세부 계약 또는 동작 정책이 아직 일부 열려 있는 항목
- `P0-후속 세부화`: P0 핵심 원칙은 정해졌지만, 운영 정책/표현 방식/세부 임계값은 구현 직전에 더 좁혀야 하는 항목

## 공통 원칙
- 제품명은 `Podoal`을 사용한다.
- P0는 사용자에게는 예매 데모지만, 내부적으로는 동시성 제어와 상태 정합성을 실제 서비스 수준으로 설명 가능해야 한다.
- PostgreSQL은 좌석, hold, reservation의 최종 진실 공급원이다.
- Redis는 queue / admission, rate limit, 짧은 TTL 상태를 처리하는 보조 계층이다.
- 같은 좌석을 두 명에게 판매하는 상태는 어떤 이유로도 허용하지 않는다.
- 프론트의 카운트다운과 표시 상태는 안내용이며, 최종 상태는 서버 응답으로 확정한다.
- 결제 또는 외부 연동이 추가되더라도 DB 락을 오래 쥔 채 네트워크 호출을 수행하지 않는다.
- 모든 쓰기 경로는 재시도 가능성과 중복 클릭 가능성을 고려한다.
- 이 문서는 기능 설명을 우선하므로 세부 DTO는 필요한 수준만 언급하고, 상세 필드는 API 계약 문서를 참조한다.

## 도메인 간 연결
- `admission / queue`는 예약 API 앞단에서 유입량을 조절한다.
- `events / seats`는 사용자가 현재 선택 가능한 좌석을 이해하는 읽기 계층이다.
- `seat hold`는 선택한 좌석을 짧게 점유하는 핵심 쓰기 계층이다.
- `reservation confirm`은 hold를 최종 판매 상태로 전환하는 확정 단계다.
- `cancel / expire`는 실패 이후에도 좌석 상태를 복구 가능한 상태로 유지하는 정리 단계다.
- 프론트 상태 UX는 위 모든 서버 상태를 과장 없이 그대로 전달하는 역할을 가진다.

---

## 1. Admission / Queue

### 상태
- `P0-초안`

### 목표
- 오픈 직후 모든 사용자가 곧바로 예약 DB 경쟁에 들어가지 않도록 예약 API 앞단에서 유입량을 조절한다.

### 범위
- admission 진입
- waiting 상태 부여
- admitted 상태 부여
- queue token 또는 동등한 입장 자격 발급
- token 만료와 재입장 안내

### 범위 제외
- 순번 예측 고도화
- SSE 기반 실시간 푸시
- 관리자용 queue 운영 UI

### 핵심 흐름
1. 사용자가 예매 페이지 진입 시 admission API를 먼저 호출한다.
2. 시스템은 즉시 입장 가능 여부를 판정하거나 waiting 상태를 부여한다.
3. 입장 가능한 사용자에게는 짧은 TTL의 queue token을 발급한다.
4. 프론트는 waiting / admitted / expired / rejected 상태를 분명히 표시한다.
5. reservation API는 필요 시 이 자격을 서버에서 다시 확인한다.

### 주요 규칙
- admission 성공은 reservation 성공이 아니다.
- queue token은 클라이언트 저장값이 아니라 서버 검증 대상이다.
- 우회 경로나 로컬 bypass는 명시적 설정 없이는 활성화되면 안 된다.
- Redis 일부 상태가 유실되더라도 PostgreSQL의 예약 진실값이 깨지면 안 된다.

### API 매핑
- `POST /api/v1/admission/enter` (초안)
- `GET /api/v1/admission/status` (초안)

### 열린 질문
- 첫 P0에서 polling만으로 충분한지, SSE를 같이 열어야 하는지
- reservation API에 queue token을 언제부터 강제할지

---

## 2. 공연 목록과 좌석 조회

### 상태
- `P0-확정`

### 목표
- 사용자가 예매 가능한 공연과 현재 좌석 상태를 이해할 수 있게 한다.
- 다만 조회 결과는 참고 스냅샷일 뿐이고, 최종 상태 판정은 hold/confirm 트랜잭션에서 이뤄진다는 점을 전제로 한다.

### 범위
- 공연 목록 조회
- 공연 좌석 상태 조회
- 구역/상태 기반 필터
- 좌석 가격 표시

### 범위 제외
- 고급 검색
- 좌석 추천
- 복잡한 캐시 무효화 전략

### 핵심 흐름
1. 사용자는 공연 목록을 조회한다.
2. 특정 공연을 선택해 좌석 상태를 조회한다.
3. 프론트는 `AVAILABLE`, `HELD`, `SOLD`를 구분해 표시한다.
4. hold 생성/취소/확정 직후에는 좌석 상태를 재조회한다.

### 주요 규칙
- 조회 응답의 `AVAILABLE`은 곧바로 선점 성공을 보장하지 않는다.
- 만료된 `HELD`가 조회 화면에 오래 남지 않도록 스케줄러 또는 지연 정리가 필요하다.
- 프론트는 stale state를 성공 상태처럼 보여주지 않는다.

### API 매핑
- `GET /api/v1/events`
- `GET /api/v1/events/{eventId}/seats`

### 열린 질문
- 좌석 조회 응답에 hold 만료 임박 정보까지 일부 노출할지 여부

---

## 3. 좌석 선택과 Seat Hold

### 상태
- `P0-확정`

### 목표
- 사용자가 선택한 좌석을 짧은 시간 동안 안전하게 점유하게 한다.
- 동시에 동일 좌석을 둘 이상의 사용자가 hold하는 상황을 막는다.

### 범위
- 다중 좌석 선택
- hold 생성
- hold TTL 표시
- idempotent 재시도

### 범위 제외
- 우선권 좌석 정책
- hold 연장 정책
- 좌석 그룹 자동 추천

### 핵심 흐름
1. 사용자가 1~4개의 좌석을 선택한다.
2. 시스템은 `seatIds`를 정규화하고 결정적 순서로 처리한다.
3. 이미 `SOLD`이거나 유효한 다른 hold가 있는 좌석이 있으면 전체 요청을 실패시킨다.
4. 가능한 경우 hold를 생성하고 좌석을 `HELD`로 전환한다.
5. 프론트는 hold 만료 시간과 선택 좌석을 표시한다.

### 주요 규칙
- 같은 좌석은 같은 시점에 한 사용자만 hold할 수 있다.
- hold TTL 기본값은 180초다.
- hold 생성은 `Idempotency-Key`를 사용해 중복 요청을 흡수한다.
- 이미 만료된 hold라면 같은 트랜잭션 안에서 정리 후 재선택 가능하게 만든다.
- `조회 후 갱신` 경쟁 패턴으로 구현하면 안 된다.

### API 매핑
- `POST /api/v1/reservations/holds`

### 구현 메모
- 대상 좌석은 `FOR UPDATE` 또는 동등한 수준의 경쟁 제어가 필요하다.
- 좌석 행 잠금 순서는 `seat_id` 오름차순 같은 결정적 기준을 따른다.
- 트랜잭션은 hold 생성과 좌석 상태 갱신까지만 짧게 유지한다.

### 열린 질문
- hold 생성 최대 좌석 수를 계속 4석으로 유지할지

---

## 4. Reservation Confirm

### 상태
- `P0-확정`

### 목표
- 유효한 hold만 최종 판매 상태로 전환한다.
- 중복 confirm이나 늦은 요청이 와도 reservation 상태가 꼬이지 않게 한다.

### 범위
- hold confirm
- reservation 생성
- 좌석 `SOLD` 전환

### 범위 제외
- 외부 결제 승인 연동의 상세 정책
- 결제 정산 후속 처리

### 핵심 흐름
1. 사용자가 hold confirm을 요청한다.
2. 시스템은 hold 상태, 만료 여부, 좌석 매핑, 소유권을 재검증한다.
3. 유효한 경우 좌석을 `SOLD`로 바꾸고 reservation을 생성한다.
4. 프론트는 최종 예약 완료 상태를 보여준다.

### 주요 규칙
- hold confirm은 hold 생성과 다른 단계다.
- confirm 시점에 hold가 만료되었다면 거절해야 한다.
- 이미 취소되었거나 확정된 hold는 다시 확정되면 안 된다.
- 중복 confirm 요청은 중복 reservation 생성 없이 안전하게 흡수되어야 한다.

### API 매핑
- `POST /api/v1/reservations/holds/{holdId}/confirm`

### 구현 메모
- confirm 시점에도 hold와 관련 좌석을 다시 잠그고 검증해야 한다.
- 결제 도입 이후에도 외부 결제 호출 동안 긴 DB 락을 유지하지 않는다.

### 열린 질문
- 결제 도입 전까지 `paymentId`의 의미를 데모 식별자로만 둘지

---

## 5. Cancel / Expire / Recovery

### 상태
- `P0-확정`

### 목표
- 사용자가 포기한 좌석과 만료된 좌석을 다시 판매 가능한 상태로 복구한다.
- 이미 확정된 좌석이 잘못 복구되는 상황을 막는다.

### 범위
- 사용자 취소
- 만료 스케줄러 또는 지연 정리
- 좌석 복구
- 상태 재정합

### 범위 제외
- 운영자 수동 복구 UI
- 복잡한 재시도 대시보드

### 핵심 흐름
1. 사용자가 hold를 취소하거나, hold TTL이 끝난다.
2. 시스템은 `HELD` 상태의 hold만 대상으로 정리를 수행한다.
3. 연관 좌석을 다시 `AVAILABLE`로 복구한다.
4. hold 상태를 `CANCELED` 또는 `EXPIRED`로 바꾼다.

### 주요 규칙
- 이미 `CONFIRMED`된 hold는 취소/만료 대상이 아니다.
- 같은 만료 작업이 여러 번 실행되어도 결과가 깨지지 않아야 한다.
- 프론트는 로컬 타이머만으로 만료를 확정하지 않고 서버 상태를 재조회해야 한다.
- 만료 후 사용자는 왜 다시 선택해야 하는지 이해할 수 있어야 한다.

### API 매핑
- `DELETE /api/v1/reservations/holds/{holdId}`
- 만료 스케줄러 또는 내부 정리 잡

### 구현 메모
- 스케줄러 기반 정리와 조회/선점 시 지연 정리를 함께 가져갈 수 있다.
- 기본 로컬 실행에서도 만료 정리 동작이 빠지지 않도록 설정과 문서를 맞춰야 한다.

### 열린 질문
- 스케줄러 주기와 배치 크기 기본값

---

## 6. 프론트 상태 UX

### 상태
- `P0-확정`

### 목표
- 서버 상태를 과장 없이 보여주고, 사용자가 다음 행동을 명확히 이해하게 한다.

### 범위
- waiting
- admitted
- loading
- empty
- hold active
- hold expired
- sold out
- error
- success

### 범위 제외
- 화려한 실시간 애니메이션
- 개인화된 추천 UX

### 핵심 흐름
1. 사용자는 admission 상태를 확인한다.
2. 좌석을 선택하고 hold를 생성한다.
3. hold가 활성화되면 남은 시간과 선택 좌석을 본다.
4. 성공, 실패, 만료, 매진, 재시도 가능 상태를 구분해서 본다.

### 주요 규칙
- 로컬에서 선택한 좌석은 서버가 hold를 만들기 전까지 성공으로 보지 않는다.
- 버튼 중복 클릭, 타임아웃 후 재시도, stale UI 복구를 명시적으로 처리한다.
- 만료, 매진, 충돌, admission 만료는 UX의 1급 상태다.
- 상태 메시지는 "무슨 일이 일어났는지"와 "지금 무엇을 해야 하는지"를 함께 알려야 한다.

### 화면 단위 기준
- Admission 화면 또는 상단 배너
- 공연 선택 목록
- 좌석 그리드
- 활성 hold 카드
- 최종 reservation 카드
- 오류/성공 메시지 영역

### 열린 질문
- admission 상태를 전용 화면으로 둘지, 좌석 화면 상단 영역으로 둘지

---

## 7. 운영성과 관측 기본 기준

### 상태
- `P0-후속 세부화`

### 목표
- 단순히 "동작했다"가 아니라, 충돌과 실패를 설명할 수 있는 최소 운영 기준을 갖춘다.

### 범위
- 로그 키 기준
- 핵심 메트릭 정의
- 최소 복구 관점 정리

### 범위 제외
- 대시보드 제품화
- 알람 정책 자동화

### 핵심 항목
- hold success rate
- hold conflict rate
- hold timeout count
- confirm success / failure count
- deadlock 또는 retry count
- admission pass rate

### 필수 로그 키
- `traceId`
- `eventId`
- `holdId`
- `seatIds`
- `idempotencyKey`
- `userId` 또는 동등한 요청 소유자 식별자

### 주요 규칙
- 충돌이 일어난 이유를 로그와 에러 코드로 설명할 수 있어야 한다.
- Redis 상태 일부가 날아가더라도 reservation 진실값은 PostgreSQL에서 복구 가능해야 한다.
- 운영자는 특정 hold, seat, reservation 상태를 기준으로 문제를 추적할 수 있어야 한다.

---

## 8. P1 확장 연결점

### 상태
- `P1`

### 목표
- P0의 좌석 정합성 원칙을 굿즈와 결제에도 그대로 확장한다.

### 확장 방향
- goods inventory reservation
- order state machine
- payment intent
- payment reconciliation
- webhook signature verification

### 유지해야 할 원칙
- inventory도 좌석과 같은 수준의 oversell 방지 기준을 따른다.
- 주문 생성과 결제사 호출을 하나의 긴 트랜잭션으로 묶지 않는다.
- 중복 승인, 중복 정산, 중복 주문 완료를 유니크 제약과 상태 검증으로 막는다.

---

## 9. 구현 우선순위

1. 공연 목록/좌석 조회의 안정된 읽기 흐름
2. seat hold 생성과 동시성 제어
3. hold confirm / cancel / expire
4. 프론트의 핵심 상태 UX 정리
5. admission / queue 계약과 서버 검증 연결
6. 운영 메트릭과 복구 기준 보강

## 10. 한 줄 결론

> **P0 기능 명세의 핵심은 "예매가 된다"가 아니라, 오픈 직후에도 같은 좌석을 두 번 팔지 않고 실패 이후에도 상태를 설명할 수 있게 만드는 것이다.**
