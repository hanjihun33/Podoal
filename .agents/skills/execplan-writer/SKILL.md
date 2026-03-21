---
name: execplan-writer
description: Use when a scoped Podoal task needs a durable implementation plan under docs/execplans. Produce a concise execution plan covering scope, affected files and modules, contract changes, concurrency and queue strategy, transaction and data-integrity constraints, test strategy, review focus, and whether the work can be split safely across git worktrees. Do not use for tiny one-file fixes that do not need durable planning.
---

# ExecPlan Writer

비단순 작업을 코딩하기 전에 쓰는 실행 계획 스킬입니다.  
Podoal에서는 "무엇을 만들지"만 정리하는 계획으로 충분하지 않습니다.  
좌석 선점, 대기열, 재고, 주문, 결제 흐름에서 어떤 정합성 제약을 지켜야 하는지까지 계획 단계에서 명시해야 합니다.

## When To Use

다음 상황에서 사용합니다.
- `prd-breakdown` 결과를 실제 구현 계획으로 바꿔야 할 때
- 여러 파일, 여러 레이어, 여러 상태 전이가 함께 바뀌는 작업일 때
- 백엔드/프론트엔드/문서/인프라 영향이 함께 있는 작업일 때
- 동시성, 대기열, 만료, 재고, 결제 재정합이 설계에 영향을 주는 작업일 때

다음 상황에서는 사용하지 않습니다.
- 한두 파일만 바꾸는 매우 작은 수정
- 이미 계획 없이도 구현 범위가 완전히 고정된 사소한 문서 수정
- 읽기 전용 조사나 최종 리뷰만 하는 작업

## Goal

구현자, 테스터, 리뷰어가 같은 문서를 보고 바로 움직일 수 있는 짧고 구체적인 계획서를 만듭니다.

계획서는 아래 질문에 답할 수 있어야 합니다.
- 이번 작업의 정확한 범위는 무엇인가
- 어떤 파일/모듈/계약이 바뀌는가
- 어떤 동시성 및 정합성 제약을 지켜야 하는가
- 어떤 테스트로 검증할 것인가
- 병렬 작업이 가능한가

## Current Repository Note

현재 저장소의 실제 구현 경로는 아래와 같습니다.

- backend: `apps/podoal-backend`
- frontend: `apps/podoal-frontend`

실행 계획에서는 이 실제 수정 경로를 기준으로 적습니다.

## Target Path

기본 경로는 아래와 같습니다.

- `docs/execplans/active/YYYY-MM-DD-<feature-name>.md`

사용자가 다른 경로를 지정하지 않았다면 이 경로를 사용합니다.  
필요한 디렉토리가 없으면 계획서 작성 시 함께 생성해도 됩니다.

## Required Sections

반드시 아래 섹션을 사용합니다.

- `Source Inputs`
- `Goal`
- `Feature Slice`
- `In Scope`
- `Out of Scope`
- `Affected Areas`
- `Contract Changes`
- `Concurrency / Queue Plan`
- `Transaction / Data Integrity Plan`
- `Security Notes`
- `Maintainability Notes`
- `Implementation Steps`
- `Test Plan`
- `Review Focus`
- `Worktree Split Decision`
- `Commit Plan`
- `Open Questions`
- `Assumptions`

## Source Inputs

계획의 근거가 된 입력을 구체적으로 적습니다.

예시:
- `prd-breakdown` 결과
- `docs/api/openapi.yaml`
- `docs/architecture/seat-hold-concurrency-policy.md`
- `docs/architecture/high-traffic-ticketing-architecture.md`
- 코드베이스 탐색 메모
- 기존 스키마나 상태 전이 정의

문서 경로나 파일 경로를 추상적으로 쓰지 말고 실제 경로로 적습니다.

## Feature Slice

아래 분류 중 하나 이상으로 작업 성격을 짧게 표시합니다.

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

가급적 실제 파일, 디렉토리, 모듈 이름을 적습니다.  
`Infra`에는 Redis 키/TTL, PostgreSQL 스키마, 스케줄러, queue token / admission token, 운영 잡, 관측성 같은 항목을 넣습니다.

## Contract Changes

다음 관점에서 변경 여부를 분명히 적습니다.

- API request / response
- error code / status code
- DTO
- DB schema
- Redis key / TTL contract
- state transition contract
- frontend-backend contract coupling

계약 변화가 없다면 `없음`이라고 명시합니다.

## Concurrency / Queue Plan

좌석, 재고, 대기열, admission 흐름이 포함되면 반드시 작성합니다.

최소한 아래 항목에 답합니다.
- 충돌 가능 자원은 무엇인가
- 어떤 락 순서 또는 버전 보호가 필요한가
- queue token / admission token 검증이 필요한가
- 만료 처리 또는 지연 정리가 필요한가
- 멱등성이 필요한 엔드포인트는 무엇인가
- Redis와 PostgreSQL의 책임 분리는 어떻게 유지할 것인가

문서 근거가 없으면 빈칸으로 두지 말고 `Open Questions`로 올립니다.

## Transaction / Data Integrity Plan

이 섹션은 Podoal에서 특히 중요합니다. 최소한 아래를 판단합니다.

- 좌석 선점과 예약 확정은 같은 트랜잭션인가, 분리 단계인가
- 재고 예약과 결제 호출은 어디서 분리되는가
- 결제사 호출은 트랜잭션 밖에서 이뤄지는가
- 부분 실패 시 보상 또는 재정합 전략은 무엇인가
- 유니크 제약, 멱등키, 상태 재검증이 필요한가
- oversell, duplicate confirm, stale state를 어떻게 막는가

## Security Notes

아래 항목 중 해당되는 것만 구체적으로 적습니다.

- 인증/인가 영향
- 외부 노출 경로
- queue token / admission token / payment token / webhook 신뢰 경계
- 민감정보 및 로그 마스킹 요구
- 관리자 또는 로컬 bypass 여부

보안 영향이 없다면 그 이유를 짧게 적습니다.

## Maintainability Notes

유지보수성 메모는 이번 작업의 구현 방식이나 리뷰 포인트에 실제 영향을 주는 내용만 적습니다.

예시:
- 소유 경계가 흐려지면 안 되는 모듈
- 중복을 늘리면 안 되는 상태 전이 로직
- 이번 작업에서 더 키우면 안 되는 복잡도 지점
- 안전한 구현을 위해 필요한 최소 리팩터링 경계

스타일 가이드 전체를 반복하지 말고, 이번 작업에 직접 관련된 내용만 적습니다.

## Implementation Steps

구현 단계는 실제 작업 순서대로 씁니다.

좋은 순서의 예:
1. 계약과 상태 전이 확정
2. 스키마 또는 저장소 계층 변경
3. 서비스 로직 구현
4. API/프론트 반영
5. 문서 갱신
6. 검증

동시성 민감 작업에서는 "계약보다 구현 먼저" 같은 순서를 피합니다.

## Test Plan

테스트는 바뀌는 위험과 직접 연결해야 합니다.

최소한 아래 관점 중 해당 항목을 적습니다.
- request validation
- business rule
- API contract
- queue / admission 검증
- seat hold concurrency
- hold expiry / release
- reservation confirm after expiry
- goods stock concurrency
- payment / reconciliation success / failure / timeout
- frontend state transitions

명령 예시는 실제 저장소 기준으로 적습니다.
- backend: `cd apps/podoal-backend && ./gradlew test`
- frontend: `cd apps/podoal-frontend && npm run build`

## Review Focus

리뷰어가 특히 봐야 할 위험을 3~6개 정도로 압축합니다.

우선순위가 높은 예시:
- 상태 전이 누락
- 락 순서 불일치
- 멱등성 깨짐
- Redis/PostgreSQL 책임 혼합
- 결제 웹훅 검증 누락
- 프론트 stale state 처리 누락

## Worktree Split Decision

아래 둘 중 하나를 명시합니다.

- `Single lane`
- `Parallel lanes allowed`

`Parallel lanes allowed`인 경우 반드시 아래를 같이 적습니다.
- 각 lane owner
- branch name
- worktree directory
- 각 lane이 소유하는 파일/모듈
- 선행 머지 순서가 있으면 그 순서

짧은 이유도 한 단락으로 적습니다.

아래가 움직이는 동안에는 기본적으로 병렬 분할을 금지합니다.
- 공유 DTO
- 공유 엔티티
- 공통 응답 계약
- queue token 규칙
- 결제 상태 머신
- 동시성 제어 핵심 로직

경계가 아주 명확하지 않으면 기본값은 `Single lane`입니다.

## Commit Plan

커밋 계획은 구현 단위와 리뷰 단위를 맞추기 위한 최소 계획만 적습니다.

예시:
- `feat(backend): add seat hold expiry reconciliation`
- `feat(frontend): reflect expired hold state`
- `docs: update openapi and concurrency notes`

커밋 수를 과도하게 쪼개지 말고, 상태 전이와 계약이 분리되어 리뷰 가능한 수준으로만 나눕니다.

## Quality Bar

- 계획은 짧고 실행 가능해야 합니다.
- 모든 핵심 섹션은 문서 근거나 코드 탐색 근거와 연결되어야 합니다.
- 모호한 영역 이름보다 실제 파일/모듈 이름을 선호합니다.
- 구현자, 테스터, 리뷰어가 다시 범위를 재해석하지 않아도 될 정도로 구체적이어야 합니다.
- Podoal의 핵심 위험인 동시성, 대기열, 만료, 재고, 결제 재정합을 빠뜨리면 좋은 계획이 아닙니다.
