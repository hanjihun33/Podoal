# Podoal Git Guide

상세 규칙은 같은 폴더의 [`GIT_FLOW.md`](./GIT_FLOW.md)를 따릅니다.

## 빠른 요약

- 기준 브랜치: `main`, `develop`
- 기능 브랜치: `feature/<area>-<work>`
- 긴급 수정: `hotfix/<area>-<issue>`
- `main` 직접 push 금지, PR로만 병합
- 커밋 형식: `type: subject` 또는 `type(area): subject`

## 영역 이름 기준

- `api` -> `apps/api`
- `web` -> `apps/web`
- `packages` -> `packages`
- `docs` -> `docs`
- `infra` -> `infra`
- `scripts` -> `scripts`

## 자주 쓰는 흐름

### 기능 브랜치 시작

```bash
git checkout develop
git pull origin develop
git checkout -b feature/api-seat-hold-expiration
```

### 작업 후 커밋

```bash
git add <changed-files>
git commit -m "feat(api): 좌석 선점 만료 처리 추가"
git push origin feature/api-seat-hold-expiration
```

### 웹 앱 검증

```bash
cd apps/web
npm run build
```

### API 검증

```bash
cd apps/api
./gradlew test
```

## 권장 습관

1. 기능 1개당 브랜치 1개
2. 구조 변경과 기능 변경은 커밋을 분리
3. API 계약 변경 시 `apps/api`, `apps/web`를 함께 검증
4. PR 본문에 실행한 테스트 명령을 그대로 남기기
5. 산출물과 비밀 정보는 절대 커밋하지 않기
