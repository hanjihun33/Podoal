---
name: prd-breakdown
description: Use when starting feature work from a Podoal PRD, architecture note, roadmap item, API contract, or another planning document under docs/. Extract the exact scope, acceptance criteria, affected backend/frontend/docs areas, contract changes, concurrency and queue impact, transaction and data-integrity risks, security implications, and open questions before implementation begins. Do not use once scope is already fixed and the task is in active implementation, test-only work, or final review.
---

# PRD Breakdown

구현이나 일정 산정 전에 사용하는 스킬입니다.  
Podoal에서는 하나의 PRD 파일만이 아니라 `docs/` 아래의 요구사항 문서, 아키텍처 문서, API 계약, 로드맵 문서를 함께 읽어 실제 구현 범위를 좁히는 데 목적이 있습니다.

기본 원칙:
- 문서를 근거로 범위를 자릅니다.
- 문서에 없는 내용을 조용히 상상해서 채우지 않습니다.
- 좌석 선점, 대기열, 재고, 주문, 결제처럼 정합성이 중요한 흐름은 반드시 별도로 표시합니다.

## When To Use

다음 상황에서 사용합니다.
- 새 기능 구현을 시작하기 전
- 큰 작업을 `P0`, `P1` 등 우선순위 슬라이스로 나눠야 할 때
- 백엔드/프론트엔드/문서 영향 범위를 먼저 정리해야 할 때
- `execplan-writer`에 넘기기 전에 작업 범위를 구조화해야 할 때

다음 상황에서는 사용하지 않습니다.
- 이미 범위가 확정된 상태에서 바로 코딩 중일 때
- 테스트만 추가하는 작업일 때
- 최종 리뷰나 버그 triage만 할 때

## Primary Inputs

우선순위는 아래 순서로 해석합니다.

1. 사용자가 지정한 목표 기능, 에픽, 이슈, PRD 섹션
2. `docs/` 아래 관련 문서
3. 루트 `README.md`
4. 루트 `AGENTS.md`
5. 현재 코드 구조와 실제 폴더 상태

Podoal에서 자주 참고할 입력 예시는 다음과 같습니다.
- `docs/architecture/seat-hold-concurrency-policy.md`
- `docs/architecture/high-traffic-ticketing-architecture.md`
- `docs/api/openapi.yaml`
- 향후 추가될 `docs/roadmap/`, `docs/runbooks/`, `docs/execplans/`

## Inputs

- 대상 기능명, PRD 섹션, 에픽, 로드맵 항목, 또는 문서 경로
- 요청된 우선순위 슬라이스 예: `P0만`, `좌석 선점만`, `굿즈 결제 제외`
- 선택적 대상 표면:
  - backend
  - frontend
  - docs
  - infra
  - cross-cutting

## Current Repository Note

현재 저장소의 실제 구현 위치는 아래와 같습니다.

- backend: `apps/podoal-backend`
- frontend: `apps/podoal-frontend`

범위와 영향 파일을 적을 때는 현재 실제 저장소 구조를 기준으로 판단합니다.

## Process

1. 요청 범위에 필요한 문서만 읽습니다.
2. 먼저 이 기능이 어떤 사용자 흐름에 속하는지 분류합니다.
   - queue / admission
   - event/seat browsing
   - seat hold / reservation
   - goods inventory / order
   - payment / reconciliation
   - docs / ops only
3. 아래 항목을 문서 근거와 함께 추출합니다.
   - 사용자 관점 동작
   - 명시적 in-scope 항목
   - 명시적 out-of-scope 항목
   - 백엔드/프론트엔드/문서/인프라 영향 범위
   - DTO, API, Redis key, DB schema, 상태 전이 영향
   - 대기열, 동시성, 트랜잭션, 만료 처리 영향
   - 보안 및 데이터 정합성 영향
   - 구현 전에 확인해야 하는 미해결 질문
4. 좌석, 재고, 주문, 결제 흐름이 들어 있으면 아래를 반드시 따로 점검합니다.
   - 중복 처리 가능성
   - 멱등성 필요 여부
   - 락 또는 버전 보호 필요 여부
   - Redis와 PostgreSQL 중 어느 쪽이 최종 진실값인지
   - 만료, 재시도, 부분 실패 시 복구 방식
5. `queue token / admission token`, 상태 전이, 에러 코드, 계약 변경의 용어는 저장소와 문서에 이미 쓰인 표현을 우선 따릅니다.
6. 문서가 모호하면 조용히 추측하지 말고 `Open Questions`와 `Assumptions`로 분리합니다.
7. 결과는 짧되, 바로 `execplan-writer` 입력으로 넘길 수 있을 정도로 구조화합니다.

## Output

결과는 기본적으로 한국어로 작성합니다. 코드 식별자, 파일 경로, API 경로, 상태값은 원문 기술 표기를 유지합니다.

반드시 아래 헤딩을 사용합니다.

- `Source Inputs`
- `Feature Slice`
- `In Scope`
- `Out of Scope`
- `Acceptance Criteria`
- `Affected Areas`
- `Contract Changes`
- `Concurrency / Queue Impact`
- `Transaction / Data Integrity Impact`
- `Security Impact`
- `Non-Functional Impact`
- `Open Questions`
- `Assumptions`

## Source Inputs

문서 근거는 추상적으로 쓰지 말고 실제 경로 또는 섹션을 적습니다.

예시:
- `docs/architecture/seat-hold-concurrency-policy.md`
- `docs/api/openapi.yaml`
- `README.md`

## Feature Slice

이 작업이 아래 중 어디에 속하는지 짧게 명시합니다.

- `P0 Queue / Admission`
- `P0 Seat Hold / Reservation`
- `P1 Goods / Order`
- `P1 Payment / Reconciliation`
- `Docs / Ops`

## Affected Areas

이 섹션은 반드시 아래 하위 분류로 나눕니다.

- `Backend`
- `Frontend`
- `Docs`
- `Infra`
- `Shared`

`Infra`에는 Redis 키/TTL, PostgreSQL 스키마, 스케줄러, 큐 토큰, 관측성, 운영 잡 등을 넣습니다.

## Contract Changes

아래 관점으로 빠짐없이 확인합니다.
- API request/response
- error code / status code
- DTO
- DB schema
- Redis key or TTL contract
- state transition contract

## Concurrency / Queue Impact

좌석, 재고, admission 흐름이 포함되면 반드시 답해야 합니다.

- 동시 요청 시 충돌 가능 지점이 어디인가
- 큐 자격 검증이 필요한가
- 락 순서 또는 버전 보호가 필요한가
- 만료 정리가 필요한가
- 동일 요청 재시도가 가능한가
- Redis는 보조 상태인가, 최종 상태인가

문서 근거가 없으면 `명시 없음`으로 두고 질문으로 올립니다.

## Transaction / Data Integrity Impact

다음 항목 중 해당되는 것을 분명히 적습니다.

- 좌석 선점과 확정이 같은 트랜잭션인가, 분리된 단계인가
- 결제사 호출이 트랜잭션 밖에서 이뤄져야 하는가
- 재고 차감과 주문 생성의 결합 방식
- 부분 실패 시 보상 또는 재정합 전략
- 멱등키 또는 유니크 제약 필요 여부

## Security Impact

다음 항목을 확인합니다.

- 인증/인가 영향
- 외부 노출 경로
- queue token / admission token / payment token / webhook 신뢰 경계
- 민감정보 노출 가능성
- 로그 마스킹 필요 여부

## Podoal Notes

- 기본 우선순위는 `P0`입니다. 사용자가 다르게 지시하지 않으면 `대기열 -> 좌석 선점 -> 예약 확정` 중심으로 정리합니다.
- 좌석과 재고는 "빠르게 보이는 처리"보다 "정확한 상태 전이"가 우선입니다.
- Redis는 대기열과 단기 상태 저장에 적합하지만, 확정 좌석/확정 주문/완료 결제의 최종 진실값으로 취급하지 않습니다.
- 굿즈 구매와 결제 연동이 포함되면 보안과 데이터 정합성 항목을 절대 생략하지 않습니다.
