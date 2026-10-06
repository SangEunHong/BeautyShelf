# BeautyShelf 프로젝트 인수인계

## 프로젝트 한 줄 소개

BeautyShelf는 화장품의 유통기한, 개봉 후 사용기한, 실제 보유분 상태를 관리하고 대시보드·알림·통계·Kakao 연동을 제공하는 Spring Boot/React 웹 애플리케이션입니다.

## 저장소 상태

| 항목 | 값 |
|---|---|
| 프로젝트 경로 | `C:\projects\BeautyShelf` |
| 현재 브랜치 | `main` |
| 원격 저장소 | `https://github.com/SangEunHong/BeautyShelf.git` |
| 마지막 커밋 | `9104f10` - 카카오 이미지 검색 품질 개선2 |
| 마지막 커밋 일시 | 2026-07-29 16:43:36 +09:00 |
| 데이터베이스 | `beautyshelf` |
| 최신 Flyway | V22 |

현재 작업 트리는 깨끗하지 않습니다. 기존 변경을 되돌리거나 덮어쓰지 말고 `git status`와 `git diff`를 먼저 읽어야 합니다.

## 현재 완료 기능

- 일반 회원가입·로그인, JWT 인증, Kakao OAuth 로그인과 계정 연결
- 이메일 인증, 비밀번호 찾기·재설정, Gmail API 메일 발송
- 사용자 정보·약관·알림 설정·계정 탈퇴와 관리자 기능
- Category, Product, ProductUnit, 상태 이력과 AcquisitionEvent 도메인
- 유통기한·개봉일·개봉 후 사용기한·D-Day 계산
- 제품 등록·목록·상세·수정·삭제, 동일 제품 추가, 명시적 재구매 표시
- 대시보드, 알림, 통계, Kakao 챗봇
- Kakao 이미지 검색, 출처 정책, URL 접근 검증, 직접 이미지 주소 검증
- Railway/Vercel 배포 설정과 `DEPLOYMENT.md`

## 현재 진행 중인 작업

Kakao 이미지 검색 결과가 지나치게 줄어드는 문제를 해결하기 위해 단계적 필터 완화를 구현 중입니다.

- STRICT/BALANCED/RECOVERY 단계
- 최대 3개 검색어, 검색어당 최대 2페이지, 전체 최대 6회 호출
- `image_url` 실패 시 `thumbnail_url` fallback
- 동일 사용자·브랜드·제품명의 기존 선택 이미지 우선 재사용
- 후보 0~3개와 직접 이미지 주소 UX 보완

주요 미커밋 파일은 `backend/src/main/java/com/beautyshelf/productimage`, `ProductRepository.java`, 관련 테스트, `frontend/src/pages/ProductCreatePage.tsx`, `ProductDetailPage.tsx`, `README.md`입니다. 신규 파일 `KakaoImageSearchPage.java`도 미추적 상태입니다.

## 해결되지 않은 문제

1. 이메일 인증 성공 후 회원가입 단계에서 기존 인증번호 `expiresAt`을 다시 검사하는 경로가 남아 있습니다. 인증번호 5분과 가입 허용 30분을 `signupValidUntil` 기준으로 분리해야 합니다.
2. `StatisticsMySqlIntegrationTest`의 기대 Flyway 버전이 V22와 일치하는지 점검해야 합니다.
3. 프론트엔드 자동 테스트 스크립트가 없습니다.
4. 외부 이미지 URL은 원본 사이트의 삭제·차단에 영향을 받습니다.
5. Kakao, Gmail API, Railway, Vercel 연동은 staging 실제 환경변수로 smoke test가 필요합니다.
6. 프론트 lint는 오류 없이 통과하지만 `NotificationContext.tsx:97` Fast Refresh 경고 1건이 있습니다.

## 다음 작업 5개

1. 현재 이미지 검색 단계적 완화 diff와 테스트를 검토합니다.
2. 백엔드 테스트·빌드와 프론트 lint·빌드를 다시 실행한 뒤 이미지 검색 변경을 기능 단위로 정리합니다.
3. 이메일 인증 code 5분과 가입 허용 30분 정책을 분리하고 재사용·동시 요청 테스트를 보강합니다.
4. Flyway V22 기준 MySQL 통합 테스트를 최신화합니다.
5. staging에서 Kakao 로그인, Gmail API, 이미지 검색, CORS, health check를 검증합니다.

## 실행 명령

### Backend

```cmd
cd C:\projects\BeautyShelf\backend
.\gradlew.bat test
.\gradlew.bat build
.\gradlew.bat bootRun
```

### Frontend

```cmd
cd C:\projects\BeautyShelf\frontend
npm ci
npm run lint
npm run dev
```

프로덕션 빌드는 공개 예시 Origin으로 검증할 수 있습니다.

```powershell
cd C:\projects\BeautyShelf\frontend
$env:VITE_API_BASE_URL='https://api.example.com'
npm.cmd run build
```

`package.json`에는 프론트엔드 테스트 스크립트가 없습니다.

## 최근 검증 결과

| 명령 | 결과 |
|---|---|
| `backend\.\gradlew.bat test` | 성공, 2026-07-31 |
| `backend\.\gradlew.bat build` | 성공, 2026-07-31 |
| `frontend\npm run lint` | 성공, 오류 0·기존 경고 1 |
| `frontend\npm run build` | 성공, 103 modules |

## 주요 설정 위치

- 공통 백엔드 설정: `backend/src/main/resources/application.yml`
- 운영 설정: `backend/src/main/resources/application-prod.yml`
- 로컬 비밀 설정: `backend/config/application-secret.yml`
- 비밀 설정 예제: `backend/config/application-secret.yml.example`
- Flyway: `backend/src/main/resources/db/migration`
- Frontend 환경변수 예제: `frontend/.env.example`
- Vite 설정: `frontend/vite.config.ts`
- 배포 가이드: `DEPLOYMENT.md`
- 전체 복구 가이드: `docs/DEVELOPMENT_ENVIRONMENT.md`
- VS Code 확장 목록: `docs/vscode-extensions.txt`

## 데이터베이스 복구

- Database: `beautyshelf`
- MySQL: 8.0.46
- 설치 경로: `C:\Program Files\MySQL\MySQL Server 8.0\bin`
- 복원 파일: `C:\projects\BeautyShelf\beautyshelf_backup_20260731.sql`
- 파일 상태: 58,557바이트, 0바이트 아님

복원 명령과 상세 순서는 `docs/DEVELOPMENT_ENVIRONMENT.md`를 따릅니다. 백업 SQL을 읽거나 커밋하지 않습니다.

## 절대로 커밋하면 안 되는 파일

- `backend/config/application-secret.yml`
- `backend/src/main/resources/application-secret.yml`
- `.env`, `.env.local`, `.env.*` 실제 환경 파일
- `%USERPROFILE%\.codex\auth.json`
- `.codex/`
- `beautyshelf_backup_*.sql`
- DB dump, private key, 인증서, 토큰, 실제 사용자 데이터

## 새 Codex 세션 시작 시 전달할 내용

```text
C:\projects\BeautyShelf의 BeautyShelf 프로젝트 개발을 이어서 진행해줘.

먼저 다음 문서를 읽어줘.
- docs/DEVELOPMENT_ENVIRONMENT.md
- docs/PROJECT_HANDOFF.md

그다음 반드시 다음을 실행해줘.
1. Get-Location
2. git rev-parse --show-toplevel
3. git branch --show-current
4. git status
5. git diff

기존 코드를 바로 변경하지 말고 현재 상태와 다음 작업을 먼저 요약해줘.
특히 커밋되지 않은 Kakao 이미지 검색 단계적 필터 완화 작업을 덮어쓰거나 되돌리지 말아줘.
수정이 필요하면 변경 범위와 검증 방법을 먼저 설명하고 내 승인을 받은 뒤 진행해줘.
application-secret.yml, .env, auth.json, DB 백업, API Key, 비밀번호, JWT Secret, OAuth 토큰의 실제 값은 출력하거나 커밋하지 말아줘.
Git commit과 push는 별도 요청이 있을 때만 실행해줘.
```
