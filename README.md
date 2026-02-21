# Podoal

티켓팅의 성패를 가르는 포도알(좌석)을 안정적으로 선점하고, 한정판 굿즈까지 안전하게 구매할 수 있는 예약 시스템입니다.

## 프로젝트 구조

```text
Podoal
├── frontend          # React + TypeScript + Vite
├── backend/podoal    # Spring Boot + Gradle
└── infra             # 인프라 관련 설정/문서 공간
```

## 요구 사항

- Node.js 20 이상
- npm 10 이상
- Java 17

## 실행 방법

### Frontend

```bash
cd frontend
npm ci
npm run dev
```

- 기본 주소: `http://localhost:5173`

### Backend

```bash
cd backend/podoal
./gradlew bootRun --args='--spring.profiles.active=local'
```

- 기본 주소: `http://localhost:8080`

## 테스트

```bash
cd backend/podoal
./gradlew test
```

- 테스트는 H2 인메모리 DB 기반 `test` 프로필로 실행됩니다.

## API 명세 초안

- OpenAPI: `docs/api/openapi.yaml`
- MVP 범위: 공연 목록 조회, 좌석 조회, 임시 선점 생성, 선점 확정, 선점 취소

## 설계 문서

- 좌석 선점 동시성 정책: `docs/backend/seat-hold-concurrency-policy.md`
