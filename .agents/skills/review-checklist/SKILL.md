---
name: review-checklist
description: Use when reviewing a Podoal change set. Review for correctness, regressions, missing tests, contract drift, concurrency and queue safety, transaction and data-integrity risk, payment and inventory consistency, maintainability, and security risk, then report findings first with concrete file references and only brief secondary summary. Do not use for implementation planning or simple diff summarization.
---

# Review Checklist

Podoal 리뷰의 기본 원칙은 "문제가 있으면 먼저 찾고, 특히 정합성이 깨질 수 있는 문제를 먼저 찾는 것"입니다.  
좌석 선점, 대기열, 재고, 주문, 결제 흐름에서는 작은 실수도 실제 서비스 결함으로 이어질 수 있으므로, 스타일보다 동작과 불변식을 우선해서 봅니다.

## When To Use

다음 상황에서 사용합니다.
- 비단순 변경사항을 리뷰할 때
- DTO, API, 상태 전이, 동시성 제어, 결제 흐름이 바뀐 작업을 볼 때
- PR 또는 변경 집합에서 회귀와 리스크를 평가할 때

다음 상황에서는 사용하지 않습니다.
- 요구사항 분해 단계
- 실행 계획 작성 단계
- 단순 diff 요약만 요청받은 경우

## Current Repository Note

현재 저장소의 실제 구현 위치는 아래와 같습니다.

- backend: `apps/podoal-backend`
- frontend: `apps/podoal-frontend`

리뷰 시 파일 참조와 영향 범위는 현재 실제 저장소 구조 기준으로 판단합니다.

## Review Agent Split

비단순 리뷰에서는 모든 검토를 한 스레드에 몰아넣지 않습니다.

- 기본적으로 `reviewer`를 사용해 정확성, 회귀, 계약 일관성, 유지보수성, 테스트 누락을 봅니다.
- 아래 영향이 있으면 `security_reviewer`도 함께 사용합니다.
  - 인증/인가
  - queue token / admission token, payment token
  - webhook
  - 외부 노출 엔드포인트
  - 민감정보 처리
  - 비밀값 노출 가능성
- 변경이 매우 작고 로컬한 경우에만 단일 리뷰 패스로 충분할 수 있습니다.
- 메인 스레드는 중복 findings를 제거하고 우선순위를 정리해 최종 리뷰 결과를 만듭니다.

## Primary Review Questions

리뷰 중 최소한 아래 질문에 답합니다.

- 구현이 승인된 범위와 일치하는가
- 동작 회귀나 누락된 edge case가 있는가
- DTO / API / DB / Redis / 상태 전이가 레이어 간에 일관적인가
- validation, auth, exposed-path 규칙이 여전히 맞는가
- 필요한 테스트가 없거나 너무 약하지 않은가
- 불필요한 복잡도나 중복이 생기지 않았는가
- ownership 경계가 흐려지지 않았는가
- 문서와 코드가 어긋나지 않았는가

## Podoal Critical Review Questions

아래는 Podoal에서 우선순위가 높은 질문입니다.  
해당 변경이 관련돼 있으면 반드시 확인합니다.

- 동일 좌석을 두 사용자에게 배정할 가능성이 생기지 않았는가
- 동일 SKU를 초과 판매할 가능성이 생기지 않았는가
- queue token / admission token 검증이 우회되지 않는가
- Redis와 PostgreSQL의 책임이 섞여 최종 진실값이 흔들리지 않는가
- 락 순서, 버전 보호, 멱등성이 깨진 지점이 없는가
- 만료와 확정이 겹치는 경계 상황에서 상태가 꼬이지 않는가
- cancel / expire 로직이 이미 확정된 좌석이나 완료 주문을 되돌리지 않는가
- payment / reconciliation success / failure / timeout / webhook retry 후 상태 재정합이 가능한가
- 프론트가 오래된 상태를 성공처럼 보여주지 않는가

## Review Areas

변경 범위에 따라 아래 항목을 중점 검토합니다.

- request validation
- business rule correctness
- DTO / API contract consistency
- error code / status code consistency
- queue / admission behavior
- seat hold / reservation state machine
- goods inventory / order state machine
- payment / reconciliation and webhook handling
- concurrency control and lock ordering
- idempotency handling
- expiry and scheduler behavior
- frontend state transitions
- logging / redaction / secrets handling
- backward compatibility
- performance-sensitive paths when relevant

## Maintainability Review Rules

유지보수성은 단순 취향 문제가 아니라, 미래 버그 위험을 키우는 경우에만 finding으로 올립니다.

다음은 리뷰 가치가 있습니다.
- 상태 전이 로직이 여러 레이어로 찢어진 경우
- 같은 비즈니스 규칙이 중복 구현된 경우
- 큐/예약/주문/결제 책임 경계가 흐려진 경우
- 매직 넘버, 하드코딩 상태값, 숨겨진 TTL이 도메인 의미를 갖는 경우
- 함수, 클래스, 컴포넌트가 너무 많은 책임을 떠안은 경우
- 테스트하기 어렵게 구조가 망가진 경우

스타일만 다른 문제는 실제 결함 위험이 없으면 finding으로 올리지 않습니다.

## Severity Guidance

가능하면 아래 기준으로 severity를 판단합니다.

- `High`
  - 데이터 정합성 훼손
  - 중복 예약/중복 결제/초과 판매 가능성
  - 인증/보안 우회
  - 계약 파손으로 인한 즉시 장애 가능성
- `Medium`
  - 특정 조건에서 상태 꼬임 가능성
  - 누락된 검증 또는 멱등성 빈틈
  - 중요한 회귀 위험
- `Low`
  - 즉시 장애는 아니지만 유지보수성 저하로 버그 위험이 커진 경우
  - 문서/테스트 누락이 다음 변경을 위험하게 만드는 경우

## Review Mode

- findings first
- highest severity first
- concrete file references
- 재현 가능한 근거 또는 논리 포함
- 스타일 전용 코멘트는 실제 결함 위험이 있을 때만 포함
- "테스트가 없다"는 말만 하지 말고 어떤 경로가 증명되지 않았는지 적습니다

## Output Format

결과는 한국어로 작성합니다. 아래 헤딩을 사용합니다.

- `Findings`
- `Open Questions`
- `Testing Gaps`
- `Residual Risks`
- `Change Summary`

## Output Guidance

- `Findings`
  - 심각도 높은 순서
  - 각 항목에 파일 참조 포함
  - 무엇이 잘못됐는지와 왜 위험한지 짧게 설명
- `Open Questions`
  - 문서나 diff만으로 확정할 수 없는 부분
- `Testing Gaps`
  - 검증되지 않은 경계 상황
  - 빠진 concurrency / queue / admission / payment 테스트
- `Residual Risks`
  - 지금 바로 막아야 할 수준은 아니지만 남아 있는 위험
- `Change Summary`
  - findings 뒤에 짧게만 요약

findings가 없으면 그 사실을 분명히 적고, 그래도 `Testing Gaps` 또는 `Residual Risks`는 남길 수 있으면 남깁니다.
