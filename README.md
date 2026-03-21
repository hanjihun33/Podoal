# Podoal

빈 좌석을 의미하는 보라색 포도알, 그 설레는 순간을 기술로 완성하는 예약 시스템 MVP입니다.

Podoal은 대규모 트래픽 환경에서 다음을 안정적으로 처리하는 것을 목표로 합니다.
- 대기열 기반 입장 제어
- 좌석 조회와 임시 선점
- 예약 확정과 취소/만료 처리
- 한정판 굿즈 주문과 결제 결과 반영

## 프로젝트 목표

핵심 목표는 "빠르게 보이는 시스템"이 아니라 "정확하게 동작하는 시스템"입니다.

- Redis는 대기열, admission control, rate limit, 짧은 TTL 상태 저장에 사용합니다.
- PostgreSQL은 좌석, 선점, 예약, 재고, 주문, 결제 상태의 최종 진실 공급원입니다.
- 대규모 동시성 상황에서도 동일 좌석 중복 판매와 한정 수량 초과 판매를 방지해야 합니다.

## 저장소 구조

문서 기준의 목표 구조는 아래와 같습니다.

```text
Podoal
├── apps
│   ├── podoal-backend/   # 대기열 및 예약 API 서버
│   └── podoal-frontend/  # 웹/모바일 클라이언트
├── docs/                 # 요구사항, 아키텍처, API, 운영 문서
└── AGENTS.md             # AI 에이전트 작업 규칙
```

현재 저장소는 아래 구조로 정리되어 있습니다.

```text
apps/podoal-backend   -> 백엔드 구현 위치
apps/podoal-frontend  -> 프론트엔드 구현 위치
```

문서를 정리하거나 새 기능을 설계할 때는 이 실제 구조를 기준으로 경로와 실행 명령을 적습니다.

## 기술 스택

- Backend: Java, Spring Boot
- Database: PostgreSQL
- Queue / Concurrency Control: Redis
- Frontend: 웹/모바일 클라이언트

## 문서 우선순위

작업 전후로 아래 문서를 우선 확인합니다.

- 에이전트 작업 규칙: [AGENTS.md](AGENTS.md)
- 문서 인덱스: [docs/README.md](docs/README.md)
- API 계약 초안: [docs/api/openapi.yaml](docs/api/openapi.yaml)
- 좌석 선점 동시성 정책: [docs/architecture/seat-hold-concurrency-policy.md](docs/architecture/seat-hold-concurrency-policy.md)
- 고트래픽 티켓팅 아키텍처: [docs/architecture/high-traffic-ticketing-architecture.md](docs/architecture/high-traffic-ticketing-architecture.md)

## 현재 실행 기준

### Frontend

```bash
cd apps/podoal-frontend
npm ci
npm run dev
```

- 기본 주소: `http://localhost:5173`

### Backend

```bash
cd apps/podoal-backend
./gradlew bootRun --args='--spring.profiles.active=local'
```

- 기본 주소: `http://localhost:8080`

## 테스트

```bash
cd apps/podoal-backend
./gradlew test
```

- 현재 테스트는 `test` 프로필 기반으로 실행됩니다.
- 동시성 민감 로직은 인메모리 테스트만으로 충분하다고 간주하지 않습니다.

## 문서 갱신 원칙

아래 변경이 생기면 문서를 함께 갱신합니다.

- API 요청/응답, 상태 코드, 에러 코드가 바뀌는 경우
- 좌석 선점, 만료, 대기열, 재고, 주문, 결제 상태 전이가 바뀌는 경우
- Redis 키 전략, PostgreSQL 스키마, 락 전략이 바뀌는 경우
- 운영 절차나 실행 방법이 바뀌는 경우

문서 구조와 세부 가이드는 [docs/README.md](docs/README.md)를 기준으로 정리합니다.
