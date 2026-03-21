---
name: implement-checklist
description: Use when an implementer is about to code a scoped Podoal change. Follow this checklist to confirm scope, ownership, contract updates, concurrency and queue rules, transaction safety, payment and inventory integrity, verification, and documentation before and after editing files. Do not use for PRD scoping, execution-plan writing, or read-only review work.
---

# Implement Checklist

구현 중에 사용하는 체크리스트입니다.  
계획 수립용이 아니라, 실제 파일을 수정하기 직전부터 마무리까지의 품질 기준을 강제하는 데 목적이 있습니다.

Podoal에서는 "코드가 돌아가는가"만으로 충분하지 않습니다.  
좌석 선점, 대기열, 재고, 주문, 결제 흐름에서 정합성이 깨지지 않는지가 더 중요합니다.

## When To Use

다음 상황에서 사용합니다.
- 범위가 정리된 기능 구현을 시작할 때
- `prd-breakdown` 또는 실행 계획을 바탕으로 실제 코딩에 들어갈 때
- 백엔드, 프론트엔드, 문서 중 하나 이상을 수정하는 작업일 때

다음 상황에서는 사용하지 않습니다.
- 요구사항을 처음 분해하는 단계
- 실행 계획만 작성하는 단계
- 읽기 전용 코드 리뷰만 하는 단계

## Current Repository Note

현재 저장소의 실제 구현 위치는 아래와 같습니다.

- backend: `apps/podoal-backend`
- frontend: `apps/podoal-frontend`

구현 체크 시에는 현재 실제 수정 파일을 기준으로 판단합니다.

## Before Editing

1. 현재 작업 범위가 최신 실행 계획 또는 사용자 지시와 일치하는지 확인합니다.
2. 수정 대상 파일과 모듈 소유 범위를 확인합니다. 다른 lane과 겹치면 먼저 조정합니다.
3. 아래 항목을 다시 확인합니다.
   - 기대 동작
   - 계약 변경 여부
   - 동시성/대기열 영향
   - 보안 영향
   - 비기능 영향
4. 관련 문서 근거를 다시 확인합니다.
   - `docs/api/*`
   - `docs/architecture/*`
   - 루트 `README.md`
   - 루트 `AGENTS.md`
5. 작업이 아래 중 어디에 속하는지 먼저 분류합니다.
   - queue / admission
   - seat hold / reservation
   - goods inventory / order
   - payment / reconciliation
   - docs only

## While Editing

### Common Rules

- 가장 작은 설계로도 정합성과 책임 분리가 유지되면 그 설계를 우선합니다.
- 컨트롤러는 얇게 유지하고 도메인 규칙은 서비스/도메인 계층이 소유하게 합니다.
- DTO 검증은 명시적으로 유지합니다.
- 외부 연동은 인터페이스 뒤로 숨깁니다.
- 설명되지 않은 하드코딩 상태값, 키, 메시지, TTL, 매직 넘버를 늘리지 않습니다.
- 하나의 비즈니스 규칙이 여러 레이어로 찢어지지 않게 합니다.
- 테스트하기 어려운 구조를 만들지 않습니다.
- 관련 없는 리팩터링은 피합니다.

### Backend Rules

- 좌석, 재고, 주문, 결제 정합성에 영향을 주는 쓰기 경로는 명시적 트랜잭션 경계를 유지합니다.
- 순진한 `조회 후 갱신` 경쟁 패턴을 만들지 않습니다.
- 공유 자원은 결정적 순서로 잠그거나 버전 보호를 적용합니다.
- 결제사 호출, 외부 API 호출, 느린 네트워크 작업 중에는 DB 락을 오래 잡지 않습니다.
- Redis는 대기열과 단기 상태에만 쓰고, 확정 좌석/확정 주문/완료 결제의 최종 진실값처럼 다루지 않습니다.
- 멱등성이 필요한 엔드포인트는 중복 호출 시 동일 상태를 안전하게 반환하거나 재정합할 수 있어야 합니다.
- 상태 전이는 암묵적으로 처리하지 말고 명시적으로 드러냅니다.

### Reservation / Inventory Rules

- 좌석 선점은 대상 seat id 정규화와 결정적 순서 처리를 유지합니다.
- 이미 SOLD이거나 만료되지 않은 HELD 좌석은 즉시 실패해야 합니다.
- 만료된 선점이나 만료된 재고 예약은 안전하게 정리된 뒤에만 재사용 가능해야 합니다.
- 예약 확정 시 선점 소유권, 만료 여부, 좌석 매핑을 재검증합니다.
- 취소/만료 로직이 이미 확정된 좌석 또는 이미 완료된 주문을 되돌리지 않도록 합니다.
- 재고 차감과 주문 상태 변경의 타이밍을 명확히 분리합니다.

### Queue Rules

- queue token / admission token, rate limit 판단은 서버 중심으로 유지합니다.
- 프론트 상태만으로 입장 자격을 신뢰하지 않습니다.
- 디버그 bypass나 로컬 전용 shortcut을 추가한다면 명시적 설정과 문서화가 필요합니다.

### Payment and Security Rules

- 결제 금액, 할인, 배송비, 최종 금액은 서버 기준으로 계산합니다.
- 클라이언트가 보낸 금액을 최종 진실값으로 사용하지 않습니다.
- 결제 웹훅은 서명, 금액, 주문 소유권 검증 전까지 신뢰하지 않습니다.
- 민감정보, 결제 토큰, queue token / admission token, 내부 비밀값은 로그에 그대로 남기지 않습니다.
- 중복 승인, 중복 정산, 중복 재고 차감, 중복 주문 완료를 막는 상태 검증 또는 유니크 제약을 의식합니다.

### Frontend Rules

- 로딩, 비어 있음, 대기 중, 만료됨, 매진됨, 오류, 성공 상태를 분리합니다.
- 로컬에서 좌석이나 수량을 선택했다고 해서 성공 상태로 간주하지 않습니다.
- 중복 클릭, 타임아웃 후 재시도, 오래된 화면 상태를 의도적으로 처리합니다.
- 백엔드 계약과 에러 코드를 임의 해석하지 않습니다.
- 대기열 만료, 선점 만료, 재고 충돌, 결제 실패 같은 서버 상태를 UX에서 분명히 표현합니다.

## Before Finishing

아래 항목의 문서 또는 반대편 표면도 같이 바뀌어야 하는지 확인합니다.

- 테스트
- OpenAPI 또는 API 문서
- 아키텍처 문서
- 실행 계획 또는 리뷰 노트
- 백엔드/프론트엔드 계약 반영
- 운영 절차 또는 실행 가이드

다음 중 해당되는 검증 명령을 가장 좁은 범위로 실행합니다.

- backend: `./gradlew test`
- frontend: `npm run build`
- 추가 검증: 변경 범위에 맞는 수동 확인 또는 통합 테스트

실행할 수 없으면 이유를 명시적으로 남깁니다.

## Required Self-Check Before Returning

응답 전에 최소한 아래를 스스로 점검합니다.

- 이번 변경이 `P0` 핵심 흐름을 깨지 않는가
- 동시성 민감 경로에서 oversell, duplicate confirm, stale state 문제가 생기지 않는가
- Redis와 PostgreSQL의 책임이 섞이지 않았는가
- 결제 또는 재고 흐름에서 부분 실패 후 재정합이 가능한가
- 문서가 코드보다 뒤처지지 않았는가

## Output

작업 완료 메시지는 한국어로 짧게 작성합니다. 아래 항목을 반드시 포함합니다.

- `Files Changed`
- `Behavior / Contract Changes`
- `Concurrency / Data Integrity Notes`
- `Tests Run`
- `Blocked Verification`
- `Docs Updated`
- `Residual Risks`

`Concurrency / Data Integrity Notes`에는 해당 작업이 좌석, 재고, 대기열, 주문, 결제 정합성에 어떤 영향을 주는지 한 줄 이상 적습니다.
