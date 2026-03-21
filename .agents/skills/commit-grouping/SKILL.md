---
name: commit-grouping
description: Use when Podoal changes are ready to be committed. Group the current diff into focused semantic commits that follow docs/GIT_FLOW.md and docs/GIT_GUIDE.md, without broad staging like git add dot. Preserve reviewability for queue / admission, reservation, inventory / order, and payment / reconciliation state changes, and avoid commit splits that would hide contract or data-integrity coupling.
---

# Commit Grouping

## Goal

완성된 변경 사항을 리뷰 가능한 커밋들로 나눕니다.

Podoal에서는 커밋을 단순히 디렉토리별로 자르면 안 됩니다.  
좌석 선점, 대기열, 재고, 주문, 결제처럼 상태 전이와 계약이 강하게 연결된 변경은 함께 리뷰되어야 합니다.

## Primary References

반드시 아래 문서를 기준으로 판단합니다.

- `docs/GIT_FLOW.md`
- `docs/GIT_GUIDE.md`

현재 저장소의 실제 영역 기준도 함께 사용합니다.

- `backend` -> `apps/podoal-backend`
- `frontend` -> `apps/podoal-frontend`
- `packages` -> `packages`
- `docs` -> `docs`

## Current Repository Note

현재 저장소의 실제 구현 위치는 아래와 같습니다.

- backend: `apps/podoal-backend`
- frontend: `apps/podoal-frontend`

커밋 그룹을 제안할 때는 현재 실제 변경 파일 기준으로 판단합니다.

## Repository Convention

커밋 메시지는 아래 형식을 기본으로 합니다.

- `<type>: <subject>`
- `<type>(<area>): <subject>`

기본 원칙:
- type은 소문자 사용
- 가능하면 `area`를 붙임
- subject는 짧고 구체적으로 작성
- 저장소의 기존 스타일처럼 간결한 한국어 제목을 우선

사용 가능한 type:

- `feat`: 기능 추가
- `fix`: 버그 수정
- `refactor`: 구조 개선, 동작 동일
- `docs`: 문서 수정
- `test`: 테스트 추가/수정
- `style`: 포맷팅/스타일 변경
- `chore`: 설정, 의존성, 빌드, 운영성 작업
- `perf`: 성능 개선

## When To Keep Changes Together

아래는 가능하면 같은 커밋으로 묶습니다.

- 하나의 상태 전이를 완성하는 변경
  - 예: seat hold 생성 로직 + 관련 DTO + 핵심 테스트
- 하나의 계약 변경을 성립시키는 변경
  - 예: API 응답 변경 + 대응 프론트 처리 + OpenAPI 문서
- 하나의 정합성 수정에 필요한 최소 변경
  - 예: 락 순서 수정 + 회귀 테스트
- 하나의 결제/재고 재정합 로직을 완성하는 변경
  - 예: webhook 처리 수정 + order state 검증 + 테스트

## When To Split Changes

아래는 분리 가능한 경우가 많습니다.

- 기능 구현과 순수 문서 정리
- 기능 구현과 별도 테스트 보강
  - 단, 테스트가 핵심 동작 이해에 필수면 같이 묶어도 됨
- 구조 리팩터링과 실제 동작 변경
- 설정/의존성 변경과 기능 변경
- 독립적인 `backend` 변경과 `frontend` 변경
  - 단, 동일 계약 변경으로 강하게 결합돼 있으면 함께 묶음

## Podoal-Specific Rules

1. `git add .`를 사용하지 않습니다.
2. 커밋은 디렉토리보다 의도와 상태 전이를 기준으로 묶습니다.
3. 좌석, 재고, 주문, 결제, 대기열 관련 변경은 "독립 커밋처럼 보이지만 실제로는 깨지는 분리"를 피합니다.
4. Redis와 PostgreSQL의 책임 분리를 바꾸는 변경은 리뷰 단위가 드러나도록 묶습니다.
5. 멱등성, 락 순서, 만료 처리, 웹훅 검증 같은 정합성 수정은 테스트 없이 기능 커밋만 남기지 않는 것을 기본값으로 봅니다.
6. 단순 포맷팅이나 잡정리는 독립 리뷰 가치가 있을 때만 별도 커밋으로 분리합니다.
7. 사용자의 기존 작업이나 이번 작업과 무관한 carry-over 변경은 제안 커밋에서 제외합니다.
8. 생성 산출물, 비밀값, 로컬 환경 파일은 커밋 대상에서 제외합니다.

## Preferred Commit Order

적절할 때 아래 순서를 우선합니다.

1. `feat`
2. `fix`
3. `test`
4. `docs`
5. `refactor`
6. `perf`
7. `style`
8. `chore`

하지만 Podoal에서는 순서보다 "리뷰 가능한 의미 단위"가 더 중요합니다.  
예를 들어 하나의 `fix(backend)` 커밋 안에 테스트가 반드시 함께 있어야 더 안전하다면 같이 묶습니다.

## Subject Guidance

- `수정`, `변경`, `작업`처럼 모호한 제목을 피합니다.
- 실제 도메인 용어를 사용합니다.
  - `대기열`
  - `입장 토큰`
  - `좌석 선점`
  - `예약 확정`
  - `선점 만료`
  - `굿즈 재고`
  - `주문 상태`
  - `결제 웹훅`
- 저장소의 기존 스타일처럼 짧고 직접적으로 씁니다.

좋은 예시:
- `feat(backend): 좌석 선점 만료 정리 추가`
- `fix(backend): 선점 확정 시 좌석 소유 검증 보강`
- `feat(frontend): 대기열 만료 상태 화면 추가`
- `test(backend): 동일 좌석 동시 선점 충돌 테스트 추가`
- `docs(docs): 좌석 선점 동시성 정책 갱신`
- `chore(backend): 예약 스케줄러 설정 분리`

## Grouping Heuristics

커밋 그룹을 제안할 때 아래 순서로 판단합니다.

1. 현재 diff에서 사용자 의도가 몇 개인지 나눕니다.
2. 각 의도에 대해 상태 전이/계약/정합성이 독립적인지 확인합니다.
3. 독립적이지 않으면 같은 커밋으로 유지합니다.
4. 독립적이면 기능, 테스트, 문서, 설정을 분리할지 판단합니다.
5. 분리 후 각 커밋이 단독 리뷰 가능한지 다시 확인합니다.

## Do Not Split Across Commits When

아래는 분리하면 리뷰와 추적이 오히려 나빠질 가능성이 큽니다.

- 동일 API 계약 변경과 그 계약을 맞추는 핵심 구현
- 같은 상태 머신 수정에 속한 서비스/엔티티/테스트
- 같은 버그를 막기 위한 락 순서 수정과 회귀 테스트
- 결제 웹훅 검증 로직과 중복 처리 방지 로직
- 대기열 자격 검증 변경과 이를 전제하는 예약 진입 로직

## Output

결과는 한국어로 반환합니다. 아래 항목을 포함합니다.

- `Proposed Commit Groups`
- `Files Per Group`
- `Commit Message`
- `Rationale`
- `Do Not Commit Yet`

각 커밋 그룹마다 아래를 분명히 적습니다.

- 어떤 의도를 담는 커밋인지
- 포함할 파일
- 추천 커밋 메시지
- 왜 이 파일들이 함께 묶여야 하는지

현재 diff에 섞여 있는 무관한 파일, 사용자 작업, 생성 산출물은 `Do Not Commit Yet`에 따로 적습니다.
