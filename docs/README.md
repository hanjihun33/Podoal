# Docs Guide

`docs/`는 Podoal의 요구사항, 아키텍처, API 계약, 협업 규칙을 관리하는 기준 디렉토리입니다.

문서를 작성할 때는 "현재 구현 상태"와 "목표 아키텍처"를 섞지 않고 구분해서 적는 것을 원칙으로 합니다.

## 현재 문서 구조

```text
docs
├── Podoal_PRD_v1.0.md     # 현재 Podoal 제품 PRD
├── Podoal_P0_API_Contract_v0.md # P0 API 계약 초안
├── Podoal_P0_Functional_Spec_v0.md # P0 기능 명세 초안
├── api/                    # OpenAPI, 요청/응답 계약 문서
├── architecture/           # 시스템 구조, 동시성 정책, 상태 전이, 운영 설계
├── CODEX_WORKFLOW.md       # Codex / 에이전트 운영 워크플로우
├── README.md               # 문서 인덱스
├── GIT_FLOW.md             # 브랜치/커밋/PR 운영 규칙
└── GIT_GUIDE.md            # 빠른 Git 사용 가이드
```

## 현재 문서 인덱스

- [docs/Podoal_PRD_v1.0.md](Podoal_PRD_v1.0.md)
  - 현재 Podoal 제품 요구사항(PRD)
  - P0/P1 범위, 핵심 사용자 플로우, 좌석/굿즈/결제 정합성 원칙
- [docs/Podoal_P0_API_Contract_v0.md](Podoal_P0_API_Contract_v0.md)
  - P0 API 계약 초안
  - 현재 확정된 events / reservations 계약과 admission / queue 초안 계약 정리
- [docs/Podoal_P0_Functional_Spec_v0.md](Podoal_P0_Functional_Spec_v0.md)
  - P0 기능 명세 초안
  - 사용자 흐름, 상태 전이, 구현 우선순위, 프론트 상태 UX 정리
- [docs/api/openapi.yaml](api/openapi.yaml)
  - 현재 API 계약 초안
  - 공연 목록 조회, 좌석 조회, 임시 선점 생성, 선점 확정, 선점 취소 범위 확인
- [docs/architecture/seat-hold-concurrency-policy.md](architecture/seat-hold-concurrency-policy.md)
  - 좌석 선점 동시성 제어, 락 전략, 만료 정책, 테스트 범위
- [docs/architecture/high-traffic-ticketing-architecture.md](architecture/high-traffic-ticketing-architecture.md)
  - Redis 대기열, admission control, PostgreSQL 중심 정합성, 운영 관점의 목표 아키텍처
- [docs/CODEX_WORKFLOW.md](CODEX_WORKFLOW.md)
  - Codex, 서브 에이전트, 실행 계획, 리뷰 노트 운영 방식
- [docs/GIT_FLOW.md](GIT_FLOW.md)
  - 협업용 브랜치/PR 규칙
- [docs/GIT_GUIDE.md](GIT_GUIDE.md)
  - 빠른 Git 사용 가이드

## 문서 작성 원칙

- API 계약이 바뀌면 `docs/api`를 먼저 갱신합니다.
- 좌석 선점, 대기열, 만료, 재고, 주문, 결제 상태 전이가 바뀌면 `docs/architecture`를 갱신합니다.
- 단순 구현 메모가 아니라, 다른 사람이 다시 읽고 구현 또는 리뷰할 수 있는 수준으로 씁니다.
- "현재 코드 기준"인지 "목표 설계 기준"인지 문서 안에서 분명히 구분합니다.
- Redis는 대기열/단기 상태, PostgreSQL은 최종 진실값이라는 원칙을 문서 전반에서 일관되게 유지합니다.
- 좌석과 재고의 동시성 제어, 멱등성, 만료 처리, 결제 재정합 같은 정합성 규칙은 추상적으로 쓰지 말고 구체적인 상태 전이와 실패 케이스까지 적습니다.

## 문서 추가 기준

아래 성격의 문서는 필요 시 새 디렉토리로 확장합니다.

```text
docs
├── api/
├── architecture/
├── execplans/active/       # 비단순 작업 실행 계획
├── execplans/archive/
├── reviews/active/         # 리뷰 노트, 후속 조치
├── reviews/archive/
├── roadmap/                # 단계별 구현 우선순위와 남은 작업
└── runbooks/               # 로컬 실행, 운영 점검, 장애 대응 절차
```

현재 이 구조가 모두 만들어져 있지 않더라도, 비단순 작업이 시작되면 문서부터 먼저 생성하는 것을 권장합니다.

## 어떤 문서를 갱신해야 하는가

- API 응답 형식이 바뀌었다:
  - `docs/api/openapi.yaml`
- 좌석 선점 규칙이나 만료 정책이 바뀌었다:
  - `docs/architecture/seat-hold-concurrency-policy.md`
- Redis 대기열 또는 admission 정책이 바뀌었다:
  - `docs/architecture/high-traffic-ticketing-architecture.md`
- 프로젝트 범위, 저장소 구조, 실행 방법이 바뀌었다:
  - 루트 `README.md`
- AI 에이전트 작업 방식, Git 안전 규칙, 문서 작업 절차가 바뀌었다:
  - 루트 `AGENTS.md`

## 권장 문서 흐름

1. 요구사항을 확인한다.
2. API 계약과 상태 전이 문서를 갱신한다.
3. 구현한다.
4. 테스트 결과와 예외 케이스를 문서에 반영한다.
5. README와 런북을 사용자 기준으로 다시 읽는다.

문서가 코드보다 늦게 따라오는 상태를 방치하지 않는 것이 Podoal 문서 정리의 기본 원칙입니다.
