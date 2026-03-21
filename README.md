# Podoal

티켓팅의 성패를 가르는 포도알(좌석)을 안정적으로 선점하고, 한정판 굿즈까지 안전하게 구매할 수 있는 예약 시스템입니다.

## 프로젝트 구조

```text
Podoal
├── apps
│   ├── api
│   │   ├── src                 # Spring Boot API 소스
│   │   ├── build.gradle
│   │   └── settings.gradle
│   └── web
│       ├── src/app             # 앱 엔트리
│       ├── src/pages/ticketing # 티켓팅 화면
│       ├── src/features        # 기능 단위 로직
│       └── src/styles          # 글로벌 스타일
├── packages                    # 공용 모듈 자리
├── docs
│   ├── api                     # OpenAPI, 계약 문서
│   └── architecture            # 시스템/도메인 설계 문서
├── infra                       # 인프라 관련 설정/문서 공간
└── scripts                     # 자동화 스크립트
```

## 요구 사항

- Node.js 20 이상
- npm 10 이상
- Java 17

## 실행 방법

### Web App

```bash
cd apps/web
npm ci
npm run dev
```

- 기본 주소: `http://localhost:5173`

### API

```bash
cd apps/api
./gradlew bootRun --args='--spring.profiles.active=local'
```

- 기본 주소: `http://localhost:8080`

## 테스트

```bash
cd apps/api
./gradlew test
```

- 테스트는 H2 인메모리 DB 기반 `test` 프로필로 실행됩니다.

## API 명세 초안

- OpenAPI: `docs/api/openapi.yaml`
- MVP 범위: 공연 목록 조회, 좌석 조회, 임시 선점 생성, 선점 확정, 선점 취소

## 설계 문서

- 좌석 선점 동시성 정책: `docs/architecture/seat-hold-concurrency-policy.md`
- 고트래픽 티켓팅 아키텍처: `docs/architecture/high-traffic-ticketing-architecture.md`
