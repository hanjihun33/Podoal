# Podoal Git Flow & Commit Convention

이 문서는 Podoal 프로젝트의 브랜치 운영, 커밋 규칙, PR 기준을 현재 저장소 구조에 맞게 정리한 가이드입니다.

## 1. 저장소 구조 기준

현재 프로젝트는 아래 구조를 기준으로 작업합니다.

```text
Podoal
├── apps
│   ├── podoal-backend
│   └── podoal-frontend
├── packages
└── docs
```

작업 범위를 설명할 때는 아래 영역명을 기준으로 통일합니다.

- `backend`: `apps/podoal-backend`
- `frontend`: `apps/podoal-frontend`
- `packages`: `packages`
- `docs`: `docs`

## 2. 브랜치 전략

### 브랜치 구조

```text
main            : 배포 기준 브랜치
develop         : 통합 개발 브랜치
feature/*       : 기능 개발 브랜치
hotfix/*        : 긴급 수정 브랜치
```

### 브랜치 규칙

- `main`
  - 직접 push 금지
  - PR로만 병합
- `develop`
  - 기능 브랜치 통합 지점
  - 항상 빌드 가능한 상태 유지
- `feature/*`
  - `develop`에서 분기
  - 하나의 작업 목적만 담기
- `hotfix/*`
  - `main`에서 분기
  - 수정 후 `main`, `develop` 모두 반영

### 브랜치 네이밍

브랜치명은 `feature/<area>-<work>` 형식을 기본으로 합니다.

- `feature/frontend-seat-selection`
- `feature/backend-hold-expiration`
- `feature/packages-shared-types`
- `feature/docs-git-guide-update`
- `hotfix/backend-seat-lock-race`

## 3. 기본 개발 플로우

### 3.1 기능 시작

```bash
git checkout develop
git pull origin develop
git checkout -b feature/<area>-<work>
```

### 3.2 작업 및 검증

작업 범위에 맞는 검증만 수행하지 말고, 계약 변경이 있으면 양쪽 앱을 함께 확인합니다.

- `apps/podoal-backend` 변경

```bash
cd apps/podoal-backend
./gradlew test
```

- `apps/podoal-frontend` 변경

```bash
cd apps/podoal-frontend
npm run build
```

- API 계약, 프록시 경로, 응답 DTO 변경
  - `apps/podoal-backend`, `apps/podoal-frontend` 둘 다 확인

### 3.3 커밋 및 푸시

```bash
git add <changed-files>
git commit -m "feat(backend): 좌석 선점 만료 처리 추가"
git push origin feature/<area>-<work>
```

### 3.4 통합

- `feature/* -> develop` PR 생성
- 리뷰와 검증 완료 후 병합
- 배포 시점에는 `develop -> main` PR 생성

## 4. 커밋 컨벤션

### 커밋 원칙

- 하나의 커밋은 하나의 의도를 가진다.
- 기능, 리팩터, 문서, 설정 변경은 가능한 분리한다.
- 디렉토리 이동이나 구조 개편은 별도 커밋으로 분리한다.

### 메시지 형식

기본 형식은 아래 둘 중 하나를 사용합니다.

```text
<type>: <subject>
<type>(<area>): <subject>
```

`area`는 선택이지만, Podoal처럼 `apps/podoal-backend`, `apps/podoal-frontend`, `packages`가 분리된 구조에서는 붙이는 것을 권장합니다.

### type 목록

- `feat`: 기능 추가
- `fix`: 버그 수정
- `refactor`: 구조 개선, 리팩터링
- `docs`: 문서 수정
- `test`: 테스트 추가/수정
- `style`: 포맷팅, 스타일 변경
- `chore`: 설정, 의존성, 빌드, 운영성 작업
- `perf`: 성능 개선

### area 예시

- `backend`
- `frontend`
- `packages`
- `docs`

### 예시

- `feat(backend): 좌석 선점 만료 스케줄러 추가`
- `fix(frontend): 좌석 상태 동기화 오류 수정`
- `refactor: 리포지토리를 apps 구조로 재정리`
- `docs(docs): Git 가이드 문서 정리`
- `chore: 공용 설정 정리`

## 5. PR 체크리스트

PR 본문에는 아래 항목을 포함합니다.

```markdown
## 변경 영역
- backend / frontend / packages / docs 중 해당 영역 명시

## 변경 사항
- 주요 변경 1
- 주요 변경 2

## 테스트
- [ ] `cd apps/podoal-backend && ./gradlew test`
- [ ] `cd apps/podoal-frontend && npm run build`
- [ ] 계약 변경 시 양쪽 앱 동작 확인

## 문서 영향
- README / API 문서 / 운영 문서 업데이트 여부

## 비고
- 마이그레이션, 환경 변수, 배포 순서 이슈
```

## 6. 충돌 해결 규칙

- 충돌 해결 후 반드시 관련 검증 재실행
- `apps/podoal-backend` 충돌이면 API 테스트 재실행
- `apps/podoal-frontend` 충돌이면 웹 빌드 재실행
- 계약 관련 충돌이면 양쪽 모두 재검증
- 임시 코드, 디버그 로그, 주석성 메모 제거 후 push

## 7. 금지 사항

- `main` 직접 push
- 생성 산출물 커밋
  - `apps/podoal-frontend/node_modules`
  - `apps/podoal-frontend/dist`
  - `apps/podoal-backend/build`
  - `apps/podoal-backend/.gradle`
- 비밀키, 토큰, 로컬 환경 파일 커밋
- 서로 다른 의도의 대형 변경을 한 커밋에 혼합
