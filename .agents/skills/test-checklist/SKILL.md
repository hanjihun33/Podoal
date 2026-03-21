---
name: test-checklist
description: Use when adding or updating tests for a Podoal change. Determine the minimum necessary validation, contract, concurrency, queue, reservation, inventory, payment, and regression checks, then run the narrowest useful verification commands and report blockers, coverage gaps, and remaining data-integrity risks clearly.
---

# Test Checklist

## Goal

범위가 정해진 변경을 실제 검증 작업으로 번역합니다.

Podoal에서는 테스트가 단순히 "동작한다"를 확인하는 용도가 아닙니다.  
대기열, 좌석 선점, 재고, 주문, 결제 흐름에서 정합성이 깨지지 않는다는 근거를 남겨야 합니다.

## When To Use

다음 상황에서 사용합니다.
- 기능 구현 후 어떤 테스트를 추가해야 할지 정리할 때
- 기존 테스트를 수정하거나 새 테스트를 설계할 때
- PR 설명 전에 실제 검증 범위를 정리해야 할 때

다음 상황에서는 사용하지 않습니다.
- 요구사항 범위를 처음 자르는 단계
- 실행 계획만 작성하는 단계
- 읽기 전용 코드 리뷰만 하는 단계

## Current Repository Note

현재 저장소의 실제 구현 위치는 아래와 같습니다.

- backend: `apps/podoal-backend`
- frontend: `apps/podoal-frontend`

검증 명령과 테스트 파일 경로는 현재 실제 저장소 구조 기준으로 잡습니다.

## Review Areas

변경 범위에 따라 아래 항목 중 필요한 것을 선택합니다.

- request validation
- business rule
- DTO / API contract consistency
- error code / status code regression
- queue / admission behavior
- seat hold concurrency
- hold expiry / release
- reservation confirm / cancel behavior
- goods inventory concurrency
- order state transition
- payment / reconciliation success / failure / timeout
- webhook verification and idempotency
- frontend loading / empty / waiting / expired / sold-out / error / success states
- regression risk on adjacent flows
- non-functional impact when relevant:
  - logging
  - backward compatibility
  - performance-sensitive paths
  - scheduler / expiry timing

## Backend Expectations

- 가장 작은 타겟 테스트부터 시작하되, 정합성 위험이 크면 통합 테스트를 우선합니다.
- 검증이나 비즈니스 규칙이 바뀌면 해당 실패 케이스도 반드시 확인합니다.
- DTO나 API 형태가 바뀌면 계약 테스트 또는 이에 준하는 응답 검증을 포함합니다.
- 동시성이나 락 의미가 중요한 경로는 인메모리 전용 테스트만으로 충분하다고 간주하지 않습니다.
- Java 실행이 가능하고 범위가 충분히 크면 `./gradlew test`를 실행합니다.

### Backend Test Level Guidance

- 단위 테스트:
  - 순수 비즈니스 규칙
  - 계산 로직
  - 상태 전이 유효성
- 통합 테스트:
  - controller + service + repository 흐름
  - 선점 생성/확정/취소/만료
  - 주문 생성과 재고 예약
  - 결제 결과 반영
- 동시성 테스트:
  - 동일 seat 또는 동일 SKU에 대한 병렬 요청
  - 중복 확정 또는 중복 취소 시도
  - 만료와 확정이 겹치는 경계 상황
- 계약 검증:
  - 응답 필드
  - 에러 코드
  - 상태 코드

## Frontend Expectations

- 저장소 표준 검증 명령을 우선 사용합니다.
- UI가 바뀌면 상태 전이를 명시적으로 확인합니다.
- 프론트는 서버의 권위 있는 상태를 잘 반영하는지 확인해야 합니다.
- 자동화가 없으면 수동 핵심 경로를 분명히 적습니다.

### Frontend Check Focus

- loading -> success
- loading -> error
- empty state
- queue waiting state
- queue expiration or admission failure
- hold countdown and hold expiration state
- sold-out or unavailable seat state
- duplicate click handling
- payment failure or timeout messaging
- stale UI recovery after refetch

## Podoal Critical Paths

아래는 Podoal에서 우선순위가 높은 핵심 검증 항목입니다.  
해당 기능을 건드렸다면 가능하면 계획에 포함합니다.

- 동일 좌석 동시 선점 시도
- 선점 만료 후 좌석 복구
- 만료된 선점의 확정 요청 거절
- 동일 hold에 대한 중복 confirm / cancel 요청
- queue token 만료 또는 admission 실패 처리
- 동일 SKU 동시 구매 시도
- 결제 성공 후 재시도 요청의 멱등성
- 결제 실패 또는 타임아웃 후 주문 상태 재정합
- webhook 중복 호출 시 중복 처리 방지
- queue token / admission token 검증 우회 여부

## Command Guidance

실행 가능한 가장 좁은 범위의 명령을 우선합니다.

예시:
- backend 전체 검증:
  - `cd apps/podoal-backend && ./gradlew test`
- frontend 전체 검증:
  - `cd apps/podoal-frontend && npm run build`

추가로 필요한 경우:
- 특정 테스트 클래스 또는 테스트 패턴 실행
- 수동 시나리오 검증
- 로컬 서버 실행 후 브라우저 흐름 점검

명령을 실행할 수 없으면 그 이유를 숨기지 말고 적습니다.

## How To Choose Test Scope

다음 순서로 결정합니다.

1. 변경이 계약을 바꾸는지 본다.
2. 상태 전이를 바꾸는지 본다.
3. 동시성/대기열/만료/결제 재정합에 영향이 있는지 본다.
4. 그 위험을 가장 직접 증명하는 테스트 레벨을 선택한다.
5. 자동화가 부족하면 수동 검증을 보강한다.

## Output

결과는 한국어로 반환합니다. 아래 헤딩을 사용합니다.

- `Added / Updated Tests`
- `Test Levels Chosen`
- `Commands Run`
- `Blocked Commands`
- `Manual Checks`
- `Coverage Gaps`
- `Residual Risks`

## Output Guidance

- `Added / Updated Tests`
  - 어떤 테스트 파일이나 시나리오를 추가/수정했는지
- `Test Levels Chosen`
  - unit / integration / concurrency / contract / manual 중 무엇을 선택했는지와 이유
- `Commands Run`
  - 실제 실행한 명령
- `Blocked Commands`
  - 실행하지 못한 명령과 이유
- `Manual Checks`
  - 자동화가 없어서 사람이 확인해야 하는 경로
- `Coverage Gaps`
  - 아직 증명하지 못한 경계 케이스
- `Residual Risks`
  - 특히 남아 있는 동시성, queue / admission, inventory / order, payment / reconciliation 정합성 리스크

`Residual Risks`는 비워 두지 말고, 정말 위험이 낮다면 왜 낮은지 짧게 적습니다.
