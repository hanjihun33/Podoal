# Docs Guide

`docs` 디렉토리는 아래 기준으로 구분합니다.

```text
docs
├── api           # OpenAPI, 요청/응답 계약 문서
├── architecture  # 시스템 구조, 동시성 정책, 기술 설계 문서
├── GIT_FLOW.md   # 브랜치/커밋/PR 운영 규칙
└── GIT_GUIDE.md  # 빠른 Git 사용 가이드
```

구분 원칙은 다음과 같습니다.

- `docs/api`
  - 실제 API 계약, 스펙, 요청/응답 형식을 문서화합니다.
- `docs/architecture`
  - 앱 구조, 동시성 제어, 상태 전이, 운영 전략 같은 설계를 문서화합니다.
- 루트 문서
  - 저장소 운영 규칙이나 협업 가이드를 둡니다.
