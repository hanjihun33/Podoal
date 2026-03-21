# Seat Hold Concurrency Policy (MVP)

## 1. 목적

동일 좌석에 대한 동시 요청이 몰려도 다음을 보장합니다.

- 한 좌석은 같은 시점에 한 사용자만 선점(HELD) 가능
- 만료된 선점은 자동 해제되어 다시 선택 가능
- 결제 확정 시 좌석 상태가 원자적으로 SOLD로 전환

## 2. 범위

- 대상 API
  - `POST /api/v1/reservations/holds`
  - `POST /api/v1/reservations/holds/{holdId}/confirm`
  - `DELETE /api/v1/reservations/holds/{holdId}`
- DB: MySQL(InnoDB) 기준
- 만료 시간: 3분(180초)

## 3. 데이터 모델 (권장 초안)

### `event_seat`

- `seat_id` (PK)
- `event_id`
- `section`, `row_label`, `seat_number`
- `price`
- `status` (`AVAILABLE`, `HELD`, `SOLD`)
- `hold_id` (nullable)
- `hold_expires_at` (nullable)
- `version` (낙관적 락 대비, 선택)

### `seat_hold`

- `hold_id` (PK)
- `event_id`
- `user_id`
- `status` (`HELD`, `CONFIRMED`, `CANCELED`, `EXPIRED`)
- `expires_at`
- `idempotency_key`
- `created_at`, `updated_at`

### `seat_hold_item`

- `hold_id`
- `seat_id`
- PK(`hold_id`, `seat_id`)

### `reservation`

- `reservation_id` (PK)
- `hold_id` (UK)
- `event_id`
- `user_id`
- `status` (`CONFIRMED`)
- `confirmed_at`

## 4. 락 전략

### 핵심 원칙

- 좌석 선점/확정/취소는 모두 DB 트랜잭션 안에서 처리
- 좌석 락 순서를 고정(예: `seat_id` 오름차순)해 데드락 확률 감소
- 좌석 행은 `SELECT ... FOR UPDATE`로 비관적 락

### 선점 생성(`POST /holds`)

1. 요청 `seatIds` 정렬
2. `idempotency_key + user_id` 조회  
   이미 같은 요청이 성공했다면 기존 hold 반환(멱등)
3. 좌석 행 조회 + `FOR UPDATE`
4. 각 좌석 상태 검사
   - `SOLD`면 실패(409)
   - `HELD`이면서 `hold_expires_at > now()`면 실패(409)
   - `HELD`이면서 만료된 경우는 같은 트랜잭션에서 먼저 해제
5. `seat_hold`, `seat_hold_item` 생성
6. `event_seat`를 `HELD`, `hold_id`, `hold_expires_at`로 업데이트
7. 커밋 후 hold 응답 반환

### 선점 확정(`POST /holds/{holdId}/confirm`)

1. `seat_hold`를 `FOR UPDATE`로 잠금
2. `status == HELD` 및 `expires_at > now()` 확인
3. 연관 좌석(`event_seat`)을 `FOR UPDATE`로 잠금
4. 좌석 모두 `hold_id == 요청 holdId`인지 검증
5. 좌석 `status -> SOLD`, `hold_id/hold_expires_at -> null` 업데이트
6. `seat_hold.status -> CONFIRMED`
7. `reservation` 생성 후 커밋

### 선점 취소(`DELETE /holds/{holdId}`)

1. `seat_hold` `FOR UPDATE`
2. `status == HELD`일 때만 취소 진행
3. 연관 좌석 잠금 후 `AVAILABLE`로 복원
4. `seat_hold.status -> CANCELED`
5. 커밋

## 5. 만료 처리 정책

### 스케줄러 방식 (MVP 권장)

- 애플리케이션 스케줄러(예: 5~10초 주기)로 만료 선점 정리
- 배치 크기 제한(예: 100~500건)으로 짧은 트랜잭션 유지

처리 순서:

1. 만료 대상 hold 조회(`status=HELD AND expires_at <= now()`)
2. 대상 hold를 묶어 좌석 복원(`AVAILABLE`, `hold_id=null`, `hold_expires_at=null`)
3. hold 상태를 `EXPIRED`로 업데이트

### API 요청 시 지연 정리

- 조회/선점 요청 중 만료 좌석을 발견하면 즉시 정리 가능
- 스케줄러 + 지연 정리를 함께 사용하면 정합성과 반응성 균형 확보

## 6. 인덱스/제약 조건

- `event_seat`: `idx_event_seat_event_status(event_id, status)`
- `event_seat`: `idx_event_seat_hold_expires(hold_expires_at)`
- `seat_hold`: `uk_hold_idempotency_user(idempotency_key, user_id)`
- `seat_hold`: `idx_hold_status_expires(status, expires_at)`
- `seat_hold_item`: `idx_hold_item_seat(seat_id)`
- `reservation`: `uk_reservation_hold(hold_id)`

## 7. 실패/재시도 정책

- 선점 충돌 시 `409 CONFLICT` + 도메인 에러코드 반환
- 멱등키 재요청은 최초 성공 응답 재사용
- DB 데드락/락 타임아웃은 짧게 설정 후 제한적 재시도(1~2회)

## 8. 관측성

- 필수 메트릭
  - 선점 성공률/충돌률
  - 평균 락 대기 시간
  - 만료 해제 건수
  - 확정 실패 사유별 건수
- 로그 키
  - `traceId`, `holdId`, `eventId`, `seatIds`, `idempotencyKey`

## 9. 구현 순서 권장

1. `event_seat`/`seat_hold`/`seat_hold_item`/`reservation` 스키마 생성
2. 선점 생성 트랜잭션 + `FOR UPDATE` 구현
3. 확정/취소 구현
4. 만료 스케줄러 구현
5. 동시성 통합 테스트(동일 좌석 동시 10~50요청)
