# Podoal Frontend

`apps/podoal-frontend`는 React 19, TypeScript, Vite 기반 웹 앱입니다. 로컬 개발에서는 `/api` 요청을 `apps/podoal-backend`의 `http://localhost:8080`으로 프록시합니다.

## 디렉토리 구조

```text
src
├── app                  # 엔트리와 최상위 앱 구성
├── pages/ticketing      # 화면 단위 UI
├── features/ticketing   # API 호출과 feature 로직
└── styles               # 글로벌 스타일
```

## 실행

```bash
npm ci
npm run dev
```

## 빌드

```bash
npm run build
```
