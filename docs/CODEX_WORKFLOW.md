# Podoal Codex Workflow

이 문서는 Podoal 저장소에서 Codex와 서브 에이전트를 어떻게 운영할지 정리한 워크플로우 가이드입니다.

목적은 단순히 "에이전트를 많이 쓰는 것"이 아니라, 대기열, 좌석 선점, 굿즈 재고, 결제 정합성이 중요한 작업을 안전한 순서로 진행하게 만드는 것입니다.

## Audience

이 문서는 다음 두 용도로 사용합니다.

- 팀 협업용 워크플로우 가이드
- `.codex/`, `.agents/`, `AGENTS.md`, 실행 계획, 리뷰 노트, 문서 운영 방식을 바꾸는 작업의 기준 문서

일반적인 작은 구현 작업에서는 매번 읽을 필요는 없지만, 아래 작업에서는 먼저 확인하는 것을 권장합니다.

- 비단순 기능 구현
- 멀티 에이전트 분업
- 실행 계획, 리뷰 노트, 문서 생명주기 정리
- 워크플로우 스킬 또는 에이전트 설정 변경

## Workflow Layers

- `AGENTS.md`
  - 저장소 전역 규칙과 영구 가드레일
- `.agents/skills/`
  - 반복 작업용 플레이북
  - `prd-breakdown`
  - `execplan-writer`
  - `implement-checklist`
  - `test-checklist`
  - `review-checklist`
  - `commit-grouping`
- `.codex/config.toml`
  - 멀티 에이전트 역할 정의
- `docs/api/`
  - 외부 계약과 OpenAPI 문서
- `docs/architecture/`
  - 동시성, 상태 전이, 시스템 구조, 운영 설계
- `docs/execplans/`
  - 실행 계획
- `docs/reviews/`
  - 리뷰 결과와 후속 조치

우선순위는 항상 `AGENTS.md`가 가장 높고, 그 아래에 스킬과 개별 에이전트 설정이 옵니다.

## Podoal Critical Invariants

아래 불변식은 워크플로우 전체에서 공통으로 지켜야 합니다.

- PostgreSQL은 좌석, 선점, 예약, 재고, 주문, 결제 확정 상태의 최종 진실 공급원입니다.
- Redis는 queue / admission, rate limit, 짧은 TTL 상태, 보조 조정 상태에 사용합니다.
- 좌석 이중 판매와 굿즈 초과 판매를 허용하는 변경은 어떤 이유로도 승인하지 않습니다.
- queue admission 성공은 예약 성공과 다릅니다.
- confirm / cancel / expire / webhook / retry 경로는 멱등성을 고려해야 합니다.
- 결제사 호출 같은 외부 네트워크 작업 중에는 핵심 DB 락을 오래 잡지 않습니다.
- 클라이언트가 보낸 금액, 성공 상태, 자격 정보는 서버 검증 전까지 신뢰하지 않습니다.

## Default Flow

기본 흐름은 아래 순서를 따릅니다.

1. 범위 분해
   - 요구사항 문서, API 문서, 아키텍처 문서를 읽고 `prd-breakdown`으로 작업 범위를 자릅니다.
   - 최소한 `In Scope`, `Out of Scope`, `Contract Changes`, `Concurrency / Queue Impact`, `Transaction / Data Integrity Impact`를 확정합니다.
2. 탐색
   - 비단순 작업이면 `explorer`를 사용해 실제 코드 경로를 확인합니다.
   - 기본 탐색 축은 `backend`, `frontend`, `contract/security`입니다.
   - `queue / admission`, `seat hold / reservation`, `goods inventory / order`, `payment / reconciliation` 중 어디가 움직이는지 먼저 분류합니다.
3. 실행 계획 작성
   - 여러 파일, 여러 레이어, 상태 전이가 함께 바뀌면 `execplan-writer`로 `docs/execplans/active/` 아래 계획서를 만듭니다.
   - 계획서에는 병렬 작업 허용 여부와 테스트 전략을 반드시 적습니다.
4. 단일 lane 여부 결정
   - 기본값은 `Single lane`입니다.
   - 아래가 움직이면 병렬 분할을 피합니다.
     - 공유 DTO
     - 공통 응답 계약
     - queue token / admission 규칙
     - 동시성 제어 핵심 로직
     - 결제 상태 머신
5. 구현
   - 범위가 작고 지역적이면 메인 스레드에서 구현합니다.
   - 구현 소유권을 분리할 필요가 있으면 `implementer`를 사용합니다.
   - 구현 전후 체크는 항상 `implement-checklist`를 따릅니다.
6. 검증
   - 계약, 동시성, 결제, 상태 전이가 바뀌면 `tester`를 분리해도 됩니다.
   - 검증은 항상 `test-checklist`를 따릅니다.
   - happy path만 보지 말고 expiry, retry, duplicate delivery, stale state를 포함합니다.
7. 리뷰
   - 비단순 변경은 `reviewer`를 기본으로 사용합니다.
   - 인증, 토큰, 결제, 웹훅, 외부 노출 경계가 있으면 `security_reviewer`를 추가합니다.
   - 리뷰 절차는 `review-checklist`를 따릅니다.
8. 문서 반영
   - 계약 문서, 아키텍처 문서, 실행 계획, 리뷰 노트가 바뀌면 `docs_writer`를 사용해 구조적으로 정리합니다.
9. 커밋 정리
   - 마지막에 `commit-grouping`으로 리뷰 가능한 커밋 단위로 묶습니다.

## Small Change Rule

아래처럼 작은 변경은 전체 흐름을 다 거치지 않아도 됩니다.

- 문서 오타 수정
- 단일 파일의 국소 UI 수정
- 명백한 로그/메시지 수정
- 계약과 상태 전이에 영향 없는 리팩터링

그래도 아래 조건 중 하나라도 있으면 기본 흐름으로 되돌아갑니다.

- API 계약 변경
- 상태 전이 변경
- queue / admission 영향
- 좌석 선점 또는 재고 차감 로직 영향
- 결제 또는 웹훅 영향
- 보안 경계 영향

## Agent Usage Guide

### explorer

읽기 전용 탐색 에이전트입니다.

다음 질문에 답하는 데 사용합니다.

- 어떤 코드 경로와 모듈이 영향을 받는가
- 어떤 DTO, 엔드포인트, 상태 전이가 연결되어 있는가
- Redis와 PostgreSQL의 책임이 어디서 나뉘는가
- 동시성, 멱등성, 만료, 보안 리스크가 어디에 있는가

### implementer

구현 소유 에이전트입니다.

다음 조건이 맞으면 사용합니다.

- 파일 경계가 비교적 명확하다
- 메인 스레드가 다른 비차단 작업을 병행할 수 있다
- 실행 계획에서 lane 소유권이 정리됐다

다음 상황에서는 메인 스레드 구현을 우선합니다.

- 바로 다음 단계가 해당 결과에 막혀 있다
- 동시성 핵심 로직을 즉시 직접 판단해야 한다
- 계약과 구현이 너무 강하게 엮여 있다

### tester

테스트와 검증 전용 에이전트입니다.

우선 확인 대상:

- 동일 좌석 동시 선점
- 선점 만료 후 복구
- 만료 후 confirm 거절
- 동일 SKU 동시 구매
- payment success / failure / timeout
- webhook replay / duplicate delivery
- queue token 만료 또는 admission 실패

### reviewer

정확성, 회귀, 유지보수성, 계약 일관성 리뷰를 담당합니다.

우선 finding 대상:

- 이중 판매 가능성
- oversell 가능성
- 만료/확정 경계 상태 꼬임
- 멱등성 누락
- Redis/PostgreSQL 책임 혼합
- 테스트 누락

### security_reviewer

보안 전용 리뷰어입니다.

다음 영향이 있을 때 추가합니다.

- auth / authz
- queue token / admission token
- payment token
- webhook
- 민감정보 로그
- 로컬 bypass 또는 디버그 shortcut

### docs_writer

문서 정리 전용 에이전트입니다.

다음 산출물을 다듬는 데 사용합니다.

- 실행 계획
- 리뷰 노트
- OpenAPI 또는 계약 요약
- 아키텍처 메모
- 런북

## Document Lifecycle

### Execution Plans

- 진행 중 계획: `docs/execplans/active/`
- 완료 또는 보관 계획: `docs/execplans/archive/`
- 기본 파일명: `YYYY-MM-DD-<feature-name>.md`
- 같은 작업의 활성 계획이 이미 있으면 새로 만들기보다 갱신을 우선합니다.

### Review Notes

- 진행 중 리뷰 노트: `docs/reviews/active/`
- 완료 또는 보관 리뷰 노트: `docs/reviews/archive/`
- 기본 파일명: `YYYY-MM-DD-<feature-name>-review.md`
- 같은 변경 집합에 대한 리뷰는 가능한 한 하나의 노트로 유지합니다.

## Maintenance Rule

실행 계획이나 리뷰 문서를 운영할 때는 아래를 지킵니다.

- active 디렉토리를 불필요하게 키우지 않습니다.
- 아직 역사적 가치가 있는 문서는 삭제보다 archive 이동을 우선합니다.
- 같은 변경 집합을 설명하는 활성 문서를 여러 개 만들지 않습니다.
- 리뷰 노트가 있으면 관련 실행 계획을 링크합니다.
- 문서가 코드보다 늦게 따라오지 않도록 계약과 상태 전이 변경 시 즉시 갱신합니다.

## Document Language

`docs/` 아래 실행 계획, 리뷰 노트, 워크플로우 문서는 기본적으로 한국어를 사용합니다.

- 섹션 제목과 본문은 한국어를 기본으로 씁니다.
- 코드 식별자, 파일 경로, 명령어, API 경로, 상태값은 기술 표기를 유지합니다.
- 영어 용어가 더 정확하면 첫 언급에서 짧게 설명한 뒤 함께 사용합니다.

## Worktree Rule

병렬 worktree는 실행 계획에서 명시적으로 허용된 경우에만 사용합니다.

병렬 분할 전에 최소한 아래가 계획서에 있어야 합니다.

- lane owner
- branch name
- worktree path
- 파일/모듈 소유 범위
- 선행 merge 순서가 있으면 그 순서

아래가 움직이는 동안에는 기본적으로 단일 lane을 유지합니다.

- 공유 DTO
- 공유 엔티티
- 공통 응답 계약
- queue token / admission 규칙
- 결제 상태 머신
- 핵심 락 전략 또는 동시성 제어 장치

## Verification Rule

검증은 "실행했다"보다 "무슨 위험을 증명했는가"가 더 중요합니다.

- backend 변경 시 `./gradlew test` 또는 범위를 좁힌 관련 테스트를 우선합니다.
- frontend 변경 시 `npm run build`와 필요한 수동 흐름 검증을 수행합니다.
- 동시성/정합성 변경은 가능한 한 통합 테스트 또는 이에 준하는 검증으로 증명합니다.
- 실행하지 못한 검증은 숨기지 말고 blocker로 남깁니다.

## Commit Preparation Rule

커밋은 디렉토리보다 의미 단위와 상태 전이를 기준으로 묶습니다.

- 하나의 계약 변경은 가능한 한 한 리뷰 단위로 보이게 묶습니다.
- 락 순서 수정, 멱등성 보강, 상태 전이 수정은 관련 테스트와 분리하지 않는 편을 기본값으로 봅니다.
- 마지막 정리는 `commit-grouping` 기준을 따릅니다.

## Reference Policy

- 이전 프로젝트나 다른 도메인에서 검증된 패턴은 참고할 수 있습니다.
- 다만 이름, 상태 전이, 불변식, 보안 경계는 Podoal 요구사항에 맞게 다시 해석해야 합니다.
- 티켓팅, 예약, 이커머스 코드를 맥락 없이 그대로 복사하지 않습니다.
- 재사용할 때는 코드 모양보다 제약과 의도를 먼저 가져옵니다.
