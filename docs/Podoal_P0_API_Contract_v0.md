# Podoal P0 API 계약 초안 v0

## 문서 정보
- 작성일: 2026-03-21
- 기준 문서:
  - `docs/Podoal_PRD_v1.0.md`
  - `docs/api/openapi.yaml`
  - `docs/architecture/seat-hold-concurrency-policy.md`
  - `docs/architecture/high-traffic-ticketing-architecture.md`
- 상태: Draft v0
- 목적: Podoal P0 범위에서 현재 구현된 API 계약과 아직 설계 초안 단계인 admission / queue 계약을 한 문서에서 구분해 정리한다.

## 표기 메모
- `확정`: 현재 `docs/api/openapi.yaml`과 구현이 비교적 맞물린 계약
- `초안`: PRD와 architecture 기준으로 정리한 P0 목표 계약. 아직 OpenAPI/구현에 모두 반영되지는 않음
- 요청/응답은 self-contained 표기를 우선한다.
- 이 문서는 `제품 요구사항 기준`과 `현재 구현 기준`을 함께 적되, 둘을 섞지 않고 상태를 구분한다.

## 요구사항 확인

| 항목 | 이번 문서 기준 |
| --- | --- |
| expected behavior | P0 기준 `admission / queue -> events -> seats -> hold -> confirm / cancel / expire` 흐름을 API 관점에서 읽을 수 있게 정리한다. |
| exact scope | 공연 목록 조회, 좌석 상태 조회, 좌석 선점 생성, 선점 확정, 선점 취소, admission / queue 초안 계약 |
| contract changes | 현재 구현 기준 확정 계약은 `docs/api/openapi.yaml`을 따른다. admission / queue는 별도 초안으로 포함하고, 추후 OpenAPI에 승격한다. |
| security impact | 현재 로컬 데모 기준으로 인증은 최소화되어 있으나, 예약 API는 후속 admission / queue token 검증을 고려한다. Idempotency-Key는 hold 생성에서 필수다. |
| non-functional impact | 좌석 선점은 짧은 트랜잭션과 3분 TTL을 전제로 한다. 동일 좌석 이중 판매 방지, 만료 정리, 멱등성, stale state 복구 가능성이 핵심이다. |

## 범위

### 포함
- `GET /api/v1/events`
- `GET /api/v1/events/{eventId}/seats`
- `POST /api/v1/reservations/holds`
- `POST /api/v1/reservations/holds/{holdId}/confirm`
- `DELETE /api/v1/reservations/holds/{holdId}`
- admission / queue P0 초안 계약

### 제외
- 굿즈 재고 예약 및 주문 API
- 외부 결제 승인/웹훅 API
- 관리자 운영 콘솔 API
- 인증/회원/권한 체계의 전체 계약
- SSE, 부하 테스트, 관측성 수집 API

## 계약 안정도 구분

### 1. 확정
- 공연 목록 조회
- 공연 좌석 상태 조회
- 좌석 임시 선점 생성
- 좌석 임시 선점 확정
- 좌석 임시 선점 취소
- `ErrorResponse` 기본 구조
- hold TTL 180초
- hold 생성 시 `Idempotency-Key` 필수

### 2. 초안 v0
- admission / queue 진입 계약
- queue token 검증 규칙
- reservation API의 queue token 강제 규칙
- 에러 코드 세분화 기준

### 3. 후속 확장
- 굿즈 재고 / 주문 / 결제 API
- payment reconciliation API
- webhook 검증 계약
- SSE push 계약

---

## 공통 규칙

### Base Path
- 공통 prefix: `/api/v1`
- 현재 확정 도메인:
  - `/api/v1/events`
  - `/api/v1/reservations`
- 초안 도메인:
  - `/api/v1/admission`

### 인증 / 자격 검증
- 현재 로컬 데모 기준으로 OpenAPI에는 인증 헤더가 필수로 정의되어 있지 않다.
- 현재 hold 생성 요청은 `userId`를 request body에 담는 임시 식별 방식을 사용한다.
- 후속 admission / queue 도입 시 예약 API는 `queue token` 또는 동등한 admission 자격 검증을 서버에서 다시 확인해야 한다.
- 클라이언트가 "입장 가능"이라고 주장하는 것만으로 예약 API를 통과시키면 안 된다.

### 공통 헤더

| 헤더 | 필수 | 설명 |
| --- | --- | --- |
| `Idempotency-Key` | `POST /api/v1/reservations/holds`에서 필수 | 동일 hold 생성 재시도를 안전하게 처리하기 위한 키 |
| `X-Queue-Token` | 초안 | admission 통과 후 예약 API 진입 자격을 증명하는 토큰 |

### 공통 포맷
- `uuid`: RFC 4122 형식 문자열
- `date`: `yyyy-MM-dd`
- `datetime`: ISO-8601 offset datetime
- 금액: 정수(`integer`)
- 시간: 초 또는 밀리초 단위는 각 필드 설명에 명시

### 공통 에러 응답

현재 확정 에러 응답 형식은 아래와 같다.

```json
{
  "code": "SEAT_ALREADY_HELD",
  "message": "요청한 좌석 중 이미 선점된 좌석이 있습니다.",
  "traceId": "9f6c1d7b4b3f"
}
```

필드 설명:
- `code`: 도메인 에러 코드
- `message`: 사용자 또는 운영자에게 보여줄 수 있는 기본 메시지
- `traceId`: 선택. 운영 추적용 식별자

### 공통 상태 코드 원칙

| HTTP | 의미 |
| --- | --- |
| `200` | 조회/확정 성공 |
| `201` | hold 생성 성공 |
| `204` | 취소 성공, 응답 body 없음 |
| `400` | 잘못된 query/path/body |
| `404` | 대상 리소스를 찾을 수 없음 |
| `409` | 현재 상태와 충돌 |
| `422` | 요청 값은 들어왔지만 도메인 유효성 위반 |
| `429` | admission / rate limit 정책상 거절 |

### P0 불변식
- 같은 좌석은 같은 시점에 한 사용자만 hold 성공할 수 있어야 한다.
- `HELD` 좌석은 TTL 만료 또는 명시적 취소 전까지 다른 사용자가 가져갈 수 없다.
- `SOLD` 좌석은 다시 `AVAILABLE`로 돌아가면 안 된다.
- `confirm`, `cancel`, `expire`는 서로 경합해도 최종 상태가 설명 가능해야 한다.
- Redis는 queue / admission의 보조 계층이고, 좌석/예약 최종 진실값은 PostgreSQL이 가진다.

---

## 1. Events

> 상태: `확정`

### Endpoint 목록

| Method | Path | 설명 |
| --- | --- | --- |
| `GET` | `/api/v1/events` | 공연 목록 조회 |
| `GET` | `/api/v1/events/{eventId}/seats` | 공연 좌석 상태 조회 |

### 1.1 `GET /api/v1/events`

배경: 사용자는 예매 가능한 공연 목록을 먼저 조회해야 한다. P0에서는 검색보다 빠른 목록 조회와 커서 기반 확장 가능성을 우선한다.

Query:

| 필드 | 필수 | 설명 |
| --- | --- | --- |
| `fromDate` | 선택 | 시작일 포함 필터 |
| `toDate` | 선택 | 종료일 포함 필터 |
| `cursor` | 선택 | 커서 기반 페이징 |
| `size` | 선택 | 기본 20, 최대 100 |

Response `200 OK`:

| 필드 | 설명 |
| --- | --- |
| `items[]` | 공연 요약 목록 |
| `items[].eventId` | 공연 ID |
| `items[].title` | 공연명 |
| `items[].venue` | 공연장 |
| `items[].startAt` | 시작 시각 |
| `items[].endAt` | 종료 시각, nullable |
| `nextCursor` | 다음 페이지 커서, nullable |

주요 에러:

| HTTP | Code | 설명 |
| --- | --- | --- |
| `400` | `VALIDATION_ERROR` | 잘못된 날짜 형식 또는 size 범위 오류 |

### 1.2 `GET /api/v1/events/{eventId}/seats`

배경: 좌석 상태 조회는 예매 UX의 출발점이지만, 최종 진실값은 조회 응답이 아니라 선점/확정 트랜잭션에서 판정한다.

Path / Query:

| 필드 | 필수 | 설명 |
| --- | --- | --- |
| `eventId` | 필수 | 공연 ID |
| `section` | 선택 | 구역 필터 |
| `status` | 선택 | `AVAILABLE`, `HELD`, `SOLD` 필터 |

Response `200 OK`:

| 필드 | 설명 |
| --- | --- |
| `eventId` | 공연 ID |
| `seats[]` | 좌석 목록 |
| `seats[].seatId` | 좌석 ID |
| `seats[].section` | 구역 |
| `seats[].row` | 행 |
| `seats[].number` | 좌석 번호 |
| `seats[].status` | `AVAILABLE`, `HELD`, `SOLD` |
| `seats[].price` | 좌석 가격 |

주요 에러:

| HTTP | Code | 설명 |
| --- | --- | --- |
| `404` | `EVENT_NOT_FOUND` | 공연이 존재하지 않음 |

v0 메모:
- 조회 응답은 현재 상태의 스냅샷이다.
- stale UI를 줄이기 위해 프론트는 hold 생성/취소/확정 직후 재조회 전략을 기본으로 둔다.
- 만료된 `HELD`가 조회에 오래 남아 있지 않도록 지연 정리 또는 스케줄러 정리가 필요하다.

---

## 2. Reservations

> 상태: `확정`

### Endpoint 목록

| Method | Path | 설명 |
| --- | --- | --- |
| `POST` | `/api/v1/reservations/holds` | 좌석 임시 선점 생성 |
| `POST` | `/api/v1/reservations/holds/{holdId}/confirm` | 임시 선점 확정 |
| `DELETE` | `/api/v1/reservations/holds/{holdId}` | 임시 선점 취소 |

### 2.1 `POST /api/v1/reservations/holds`

배경: 좌석 선점은 P0의 핵심 쓰기 API다. 이 API는 좌석 경쟁이 몰리는 상황에서도 동일 좌석 이중 배정을 허용하면 안 된다.

헤더:

| 헤더 | 필수 | 설명 |
| --- | --- | --- |
| `Idempotency-Key` | 필수 | 동일 hold 생성 재시도 흡수 |

Request:

| 필드 | 설명 |
| --- | --- |
| `eventId` | 공연 ID |
| `seatIds[]` | 1~4개 좌석 ID |
| `userId` | 인증 연동 전 임시 식별자 |

Response `201 Created`:

| 필드 | 설명 |
| --- | --- |
| `holdId` | hold ID |
| `eventId` | 공연 ID |
| `seatIds[]` | hold된 좌석 ID 목록 |
| `userId` | 요청 사용자 식별자 |
| `status` | `HELD` |
| `expiresAt` | 만료 시각 |
| `createdAt` | 생성 시각 |

주요 에러:

| HTTP | Code | 설명 |
| --- | --- | --- |
| `409` | `SEAT_ALREADY_HELD` | 요청 좌석 중 이미 선점된 좌석 존재 |
| `409` | `SEAT_ALREADY_SOLD` | 요청 좌석 중 이미 판매된 좌석 존재 |
| `422` | `VALIDATION_ERROR` | `seatIds` 개수/형식 오류 |

동시성 메모:
- `seatIds`는 정규화 후 결정적 순서로 처리한다.
- 이미 만료된 hold가 있으면 같은 트랜잭션 안에서 정리 후 재시도 가능하게 만든다.
- 읽기 응답이 `AVAILABLE`였더라도 이 API 시점의 트랜잭션 판정이 최종이다.

### 2.2 `POST /api/v1/reservations/holds/{holdId}/confirm`

배경: 결제 대기 동안 긴 DB 락을 유지하지 않기 위해 hold와 confirm을 분리한다. confirm은 hold 유효성 재검증 뒤 최종 `SOLD` 반영을 수행한다.

Path:

| 필드 | 설명 |
| --- | --- |
| `holdId` | hold ID |

Request:

| 필드 | 설명 |
| --- | --- |
| `paymentId` | 외부 결제 완료 식별자 또는 데모용 식별자 |

Response `200 OK`:

| 필드 | 설명 |
| --- | --- |
| `reservationId` | reservation ID |
| `eventId` | 공연 ID |
| `seatIds[]` | 최종 예약 좌석 ID 목록 |
| `userId` | hold 소유 사용자 |
| `status` | `CONFIRMED` |
| `confirmedAt` | 확정 시각 |

주요 에러:

| HTTP | Code | 설명 |
| --- | --- | --- |
| `404` | `HOLD_NOT_FOUND` | hold가 존재하지 않음 |
| `409` | `HOLD_EXPIRED` | hold가 만료됨 |
| `409` | `INVALID_HOLD_STATE` | 이미 취소되었거나 확정된 hold |

정합성 메모:
- confirm 시점에 hold 상태, 만료 여부, 좌석 매핑, 소유권을 다시 검증한다.
- 같은 confirm 요청이 여러 번 와도 중복 reservation 생성이 일어나지 않아야 한다.
- 이미 `SOLD`로 확정된 좌석을 다시 선점 가능 상태로 바꾸면 안 된다.

### 2.3 `DELETE /api/v1/reservations/holds/{holdId}`

배경: 사용자가 명시적으로 선점을 포기할 수 있어야 하며, 취소 성공 시 좌석은 즉시 다른 사용자에게 다시 노출될 수 있어야 한다.

Path:

| 필드 | 설명 |
| --- | --- |
| `holdId` | hold ID |

Response `204 No Content`

주요 에러:

| HTTP | Code | 설명 |
| --- | --- | --- |
| `404` | `HOLD_NOT_FOUND` | hold가 존재하지 않음 |
| `409` | `INVALID_HOLD_STATE` | 이미 확정되었거나 만료된 hold |

취소/만료 메모:
- 취소는 `HELD` 상태에서만 허용한다.
- 이미 `CONFIRMED`인 hold를 취소로 되돌리면 안 된다.
- 만료와 취소가 동시에 들어와도 최종 좌석 상태는 설명 가능해야 한다.

---

## 3. Admission / Queue

> 상태: `초안 v0`
>
> 현재 PRD와 architecture에는 포함되지만, 아직 `docs/api/openapi.yaml`에는 반영되지 않은 목표 계약이다.

### 목표
- 모든 사용자를 바로 reservation API로 보내지 않는다.
- 예약 API 앞단에서 유입량을 평탄화한다.
- admission 성공과 reservation 성공을 분리한다.

### 초안 Endpoint 목록

| Method | Path | 설명 |
| --- | --- | --- |
| `POST` | `/api/v1/admission/enter` | 입장 가능 여부 판정 및 대기열 진입 |
| `GET` | `/api/v1/admission/status` | 현재 대기 상태 또는 입장 가능 상태 조회 |

### 3.1 `POST /api/v1/admission/enter`

Request 초안:

| 필드 | 설명 |
| --- | --- |
| `eventId` | 공연 ID |
| `userId` | 사용자 식별자 |

Response 예시:

- 즉시 입장 가능

```json
{
  "status": "ADMITTED",
  "eventId": "5c80d9fb-cc4d-4707-a196-3bc0c8cf22e0",
  "queueToken": "qt_live_123",
  "expiresAt": "2026-03-21T20:15:00+09:00"
}
```

- 대기열 진입

```json
{
  "status": "WAITING",
  "eventId": "5c80d9fb-cc4d-4707-a196-3bc0c8cf22e0",
  "queueId": "q_123",
  "position": 1284,
  "estimatedWaitSeconds": 540
}
```

주요 정책 메모:
- `queueToken`은 짧은 TTL을 가진다.
- `ADMITTED`는 reservation 성공이 아니라, reservation API 호출 자격이 열렸다는 의미다.
- rate limit 또는 queue quota 정책으로 `429`를 반환할 수 있다.

### 3.2 `GET /api/v1/admission/status`

Query 초안:

| 필드 | 설명 |
| --- | --- |
| `eventId` | 공연 ID |
| `queueId` | 대기열 식별자 또는 동등한 상태 조회 키 |

Response 초안:

| 필드 | 설명 |
| --- | --- |
| `status` | `WAITING`, `ADMITTED`, `EXPIRED`, `REJECTED` |
| `position` | 현재 대기 순번, nullable |
| `estimatedWaitSeconds` | 예상 대기 시간, nullable |
| `queueToken` | 입장 가능 시 발급, nullable |
| `expiresAt` | 토큰 만료 시각, nullable |

v0 메모:
- 초기 P0에서는 polling으로 시작하고, 후속에 SSE로 확장할 수 있다.
- reservation API는 최종적으로 `queueToken`을 서버에서 다시 검증해야 한다.
- Redis 상태 일부가 유실돼도 PostgreSQL의 reservation 진실값이 깨지면 안 된다.

---

## 4. 상태 / enum 초안

### Seat Status
- `AVAILABLE`
- `HELD`
- `SOLD`

### Hold Status
- `HELD`
- `CONFIRMED`
- `CANCELED`
- `EXPIRED`

### Reservation Status
- `CONFIRMED`

### Admission Status
- `WAITING`
- `ADMITTED`
- `EXPIRED`
- `REJECTED`

---

## 5. 에러 코드 초안

현재 OpenAPI는 `ErrorResponse` 구조만 확정하고, 세부 도메인 코드는 예시 수준이다. P0에서 우선 관리할 코드는 아래 정도를 기준으로 삼는다.

| Code | 의미 |
| --- | --- |
| `VALIDATION_ERROR` | 형식, 필수값, 범위 오류 |
| `EVENT_NOT_FOUND` | 공연을 찾을 수 없음 |
| `HOLD_NOT_FOUND` | hold를 찾을 수 없음 |
| `SEAT_ALREADY_HELD` | 좌석이 다른 hold에 의해 점유 중 |
| `SEAT_ALREADY_SOLD` | 좌석이 이미 판매됨 |
| `HOLD_EXPIRED` | hold TTL이 지남 |
| `INVALID_HOLD_STATE` | 현재 hold 상태에서 허용되지 않는 동작 |
| `ADMISSION_REQUIRED` | reservation API 진입 자격 없음 |
| `QUEUE_TOKEN_EXPIRED` | queue token 만료 |
| `RATE_LIMITED` | admission / queue 정책상 대기 또는 거절 |

---

## 6. 문서 운영 메모

- 현재 구현과 1차 기준은 `docs/api/openapi.yaml`이다.
- admission / queue가 실제 구현되면 이 문서의 초안 섹션을 OpenAPI와 동기화해야 한다.
- 좌석 선점 TTL, 에러 코드, queue token 정책, idempotency 규칙이 바뀌면 이 문서를 함께 갱신해야 한다.
- P1의 굿즈 / 주문 / 결제 API는 별도 계약 문서 또는 이 문서의 후속 버전으로 확장한다.
