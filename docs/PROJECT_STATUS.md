# BeautyShelf 프로젝트 상태

> 기준일: 2026-07-31 (Asia/Seoul)
> 목적: 새 Windows와 새 Codex 세션에서 기존 대화 없이 현재 개발 상태를 이어갑니다.
> 저장소 규칙: 작업 전 루트 `AGENTS.md`를 먼저 읽습니다.

## 1. 프로젝트 요약

BeautyShelf는 화장품의 유통기한, 개봉 후 사용기한과 개별 보유 상태를 관리하는 Spring Boot/React 웹 애플리케이션입니다. 동일 제품을 여러 개 보유하는 상황을 위해 제품 공통 정보인 `Product`와 실제 보유분인 `ProductUnit`을 분리했습니다. 일반 로그인과 Kakao 로그인, 제품·기한 관리, 알림, 통계, Kakao 챗봇, 관리자 기능과 제품 이미지 검색을 제공합니다.

| 항목 | 현재 값 |
|---|---|
| 저장소 경로 | `C:\projects\BeautyShelf` |
| 브랜치 | `main` |
| 원격 저장소 | `origin` → `https://github.com/SangEunHong/BeautyShelf.git` |
| 원격 동기화 상태 | `origin/main`과 최신 commit 기준 동일 |
| 최신 commit | `9104f104b39d464c917290d790804c92518df466` |
| commit 메시지 | `카카오 이미지 검색 품질 개선2` |
| commit 일시 | 2026-07-29 |
| 작업 트리 | 변경 있음, staged 변경 없음 |
| Database | MySQL `beautyshelf` |
| 최신 Flyway | V22 |
| Backend test 파일 | 35개 |
| Frontend test 파일 | 0개 |

## 2. 기술 스택

| 구분 | 기술 | 적용 내용 |
|---|---|---|
| Backend | Java 21, Spring Boot 3.3.5 | REST API, 도메인 Service와 외부 연동을 구현합니다. |
| Security | Spring Security, JJWT 0.12.6, BCrypt | JWT 인증, 권한과 비밀번호를 처리합니다. |
| Persistence | Spring Data JPA, MySQL 8.0 | Entity 관계와 사용자별 데이터를 저장합니다. |
| Migration | Flyway | V1부터 V22까지 schema를 관리합니다. |
| Frontend | React 18.3, TypeScript 5.6, Vite 5.4 | SPA 화면, 보호 route와 API 연동을 구현합니다. |
| Email | JavaMailSender, Resend HTTPS API | 로컬 SMTP와 운영 Resend를 선택합니다. |
| Kakao | OAuth, Image Search, Chatbot Skill | 로그인, 이미지 후보와 챗봇 연결을 제공합니다. |
| Test | JUnit 5, Spring Boot Test, Security Test | Backend 단위·통합 테스트를 구성합니다. |
| Deployment | Docker, Railway, Vercel | Backend/MySQL과 Frontend 배포 설정을 제공합니다. |

## 3. 주요 구조

### Backend

```text
backend/src/main/java/com/beautyshelf/
├─ auth/          인증, 이메일, 계정 복구, Kakao OAuth
├─ category/      카테고리 조회와 관리자 CRUD
├─ chatbot/       Kakao 연결 코드와 Skill 응답
├─ common/        ApiResponse와 공통 예외
├─ config/        CORS, bootstrap과 외부 설정
├─ dashboard/     사용자·관리자 대시보드
├─ health/        Railway health endpoint
├─ notification/  알림, 설정과 scheduler
├─ product/       Product, ProductUnit, AcquisitionEvent, 상태 이력
├─ productimage/  Kakao 검색, 출처 정책과 URL 검증
├─ security/      JWT filter와 Spring Security
├─ statistics/    사용 결과·재구매 제품 통계
├─ user/          프로필과 관리자 회원 관리
└─ withdrawal/    계정 탈퇴와 재가입 유예
```

### Frontend

```text
frontend/src/
├─ api/           공통 Fetch client와 도메인 API
├─ auth/          token 저장, ProtectedRoute와 AdminRoute
├─ components/    공통 UI, layout와 제품 컴포넌트
├─ notifications/ 전역 알림 상태
├─ pages/         사용자·관리자 화면
├─ styles/        공통 앱 스타일
└─ App.tsx        route 구성
```

### 주요 문서

- 프로젝트 소개와 실행: `README.md`
- 저장소 작업 규칙: `AGENTS.md`
- 개발환경 복구: `docs/DEVELOPMENT_ENVIRONMENT.md`
- 간단 인수인계: `docs/PROJECT_HANDOFF.md`
- 현재 상태: `docs/PROJECT_STATUS.md`
- 배포 절차: `DEPLOYMENT.md`
- VS Code 확장: `docs/vscode-extensions.txt`

## 4. 기능 진행 상태

상태 값은 `완료`, `일부 구현`, `개발 중`, `보완 필요`, `미구현`을 사용합니다.

| 영역 | 기능 | 상태 | 현재 내용 | 남은 작업 |
|---|---|---|---|---|
| 인증 | 일반 회원가입·로그인 | 보완 필요 | 이메일 인증, 약관, BCrypt와 JWT 로그인을 제공합니다. | 인증 완료 후 가입 허용 30분 검증을 수정합니다. |
| 인증 | Kakao OAuth | 완료 | 로그인 URL, callback, 계정 연결·해제와 상태 조회를 제공합니다. | staging Redirect URI를 실제 검증합니다. |
| 인증 | 계정 복구 | 완료 | 아이디 찾기, 비밀번호 인증·재설정을 제공합니다. | 외부 메일 환경 smoke test가 필요합니다. |
| Email | SMTP/Resend | 일부 구현 | `EMAIL_PROVIDER`로 로컬 SMTP와 운영 Resend를 선택합니다. | Railway에서 실제 발신 도메인과 timeout을 검증합니다. |
| 사용자 | 프로필·비밀번호·알림 설정 | 완료 | 사용자 정보와 설정을 조회·변경합니다. | 운영 접근성 점검이 남아 있습니다. |
| 사용자 | 탈퇴·재가입 유예 | 완료 | HMAC 식별자와 cooldown을 사용합니다. | 운영 cleanup scheduler를 관찰합니다. |
| 관리자 | 회원·카테고리·지표 | 완료 | ADMIN route와 API를 제공합니다. | 권한 회귀 테스트를 유지합니다. |
| 제품 | Product CRUD | 완료 | 등록, 목록, 상세, 수정과 삭제를 제공합니다. | 목록 query 성능을 운영 데이터에서 확인합니다. |
| 보유분 | ProductUnit | 완료 | 다중 보유, 현재 제품, 상태 전이와 이력을 관리합니다. | UI 회귀 테스트를 추가합니다. |
| 기한 | 권장 사용기한·D-Day | 완료 | 유통기한과 개봉 후 만료일 중 빠른 날짜를 사용합니다. | 공통 Clock 정책을 확대합니다. |
| 재구매 | 명시적 재구매 | 완료 | ADDITIONAL 이벤트의 `countsAsRepurchase`를 unit·product·통계에 반영합니다. | staging 데이터로 확인합니다. |
| 이미지 | Kakao 이미지 검색 | 개발 중 | 출처 차단, 품질 점수, URL 검증과 직접 주소 입력을 제공합니다. | 현재 미커밋 단계적 완화 작업을 마무리합니다. |
| Dashboard | 보유·기한·추천 | 완료 | KPI, 기한 분포, 우선 사용과 최근 제품을 제공합니다. | query 성능과 empty state를 회귀 확인합니다. |
| 알림 | 생성·읽음·기한 결정 | 완료 | scheduler와 사용자 설정을 사용합니다. | 운영 scheduler와 timezone을 확인합니다. |
| 통계 | 사용 결과·재구매 KPI | 완료 | 제품·월별·카테고리 사용 결과와 사용율을 제공합니다. | V22 통합 테스트 기대값을 갱신합니다. |
| 챗봇 | 연결·조회·간편 등록 | 완료 | 6자리 코드, `연결 ABC123` 형식과 Kakao Skill을 제공합니다. | 실제 채널 smoke test가 필요합니다. |
| Frontend | 주요 화면·반응형 | 완료 | 공개·보호·관리자 route와 운영형 empty state를 제공합니다. | 자동 UI 테스트가 없습니다. |
| 배포 | Railway/Vercel 준비 | 일부 구현 | Dockerfile, prod profile, Vercel rewrite와 배포 문서를 제공합니다. | 실제 staging 배포 검증이 남아 있습니다. |
| 이미지 저장 | 외부 URL 저장 | 일부 구현 | 대표 이미지 URL과 출처를 MySQL에 저장합니다. | 장기 보존용 object storage는 미구현입니다. |

## 5. 핵심 정책

### Product와 ProductUnit

- Product는 제품 공통 정보를 관리합니다.
- ProductUnit은 실제 보유분별 유통기한, 등록일, 개봉일, 상태, 위치와 메모를 관리합니다.
- 동일 제품 수량을 하나의 단위로 합치지 않습니다.

### 사용기한

```text
개봉 후 만료일 = 개봉일 + 개봉 후 사용 개월 수
권장 사용기한 = 유통기한과 개봉 후 만료일 중 더 빠른 날짜
D-Day = 권장 사용기한 - 오늘
```

미개봉은 유통기한을 기준으로 처리합니다. 개봉일 또는 개봉 후 사용 개월 수가 없으면 개봉 후 만료일을 만들지 않습니다.

### 명시적 재구매

- 이벤트 타입: `INITIAL`, `ADDITIONAL`, `LEGACY`
- 신규 Product 등록: `INITIAL`
- 기존 Product에 보유분 추가: `ADDITIONAL`
- ProductUnit `별도 재구매`: ADDITIONAL + `countsAsRepurchase=true`
- Product `재구매 제품`: 위 이벤트에 연결된 ProductUnit이 하나 이상 존재
- 통계: 조건을 만족하는 `COUNT(DISTINCT product_id)`
- 사용완료 개수, 보유 수량, 등록일과 단순 ADDITIONAL 존재는 재구매 기준이 아닙니다.

### 사용율

```text
사용율 = FINISHED / (FINISHED + DISCARDED) × 100
```

`UNOPENED`, `IN_USE`는 분모에서 제외합니다. 결과가 없으면 0%가 아니라 기록 없음으로 처리합니다.

## 6. 최근 Git 이력

| Commit | 날짜 | 작업 | 주요 내용 |
|---|---|---|---|
| `9104f10` | 2026-07-29 | 카카오 이미지 검색 품질 개선2 | 출처 정책 분리, 직접 URL 검증, candidate UI를 개선했습니다. |
| `bbc0790` | 2026-07-29 | 카카오 이미지 검색 품질 개선 | URL verifier, 품질 점수, 출처 차단과 관련 테스트를 추가했습니다. |
| `6d42aab` | 2026-07-29 | Spring 생성자 수정 | `KakaoImageSearchApiClient` 운영 생성자 선택 문제를 수정했습니다. |
| `d9454ff` | 2026-07-29 | 이미지 API를 Kakao로 변경 | Naver Shopping provider를 제거하고 Kakao Image Search로 전환했습니다. |
| `9f6214a` | 2026-07-28 | 챗봇 연결 안내 수정 | 코드 누락·미연결 분기에 공통 안내 문구를 적용했습니다. |
| `84b2027` | 2026-07-28 | 챗봇 응답 메시지 수정 | 웹 연결 상태와 Kakao 명령 안내 UI를 정리했습니다. |
| `f21a34a` | 2026-07-28 | 로그인 후 화면 UI 수정 | Dashboard, 제품 목록, 알림, 통계 empty state를 개선했습니다. |
| `36d00d4` | 2026-07-28 | 이메일 인증 수정 | `signupValidUntil`, V22 migration과 Signup 타이머를 추가했습니다. |
| `8104675` | 2026-07-28 | Resend email 추가 | EmailSender 추상화와 SMTP/Resend 구현체를 추가했습니다. |
| `85d2f8e` | 2026-07-24 | Vercel/Railway 배포 준비 | Dockerfile, prod profile, CORS와 배포 문서를 구성했습니다. |

## 7. 현재 미커밋 변경

staged 변경은 없습니다. 다음 변경은 사용자가 진행한 작업이므로 되돌리거나 덮어쓰지 않습니다.

### 이미지 검색 Backend

| 파일 | 변경 내용 |
|---|---|
| `backend/src/main/java/com/beautyshelf/product/ProductRepository.java` | 사용자별 최근 이미지 Product 최대 50개 조회를 추가했습니다. |
| `backend/src/main/java/com/beautyshelf/productimage/KakaoImageSearchPage.java` | documents와 `isEnd`를 전달하는 page 응답을 추가했습니다. |
| `KakaoImageSearchClient.java` | query와 page를 받도록 계약을 변경했습니다. |
| `KakaoImageSearchApiClient.java` | page 1~2, size 50, `meta.is_end` mapping을 추가했습니다. |
| `KakaoImageSearchProvider.java` | 단계적 후보 선정, 호출·검증 상한과 thumbnail fallback을 구현했습니다. |
| `ProductImageSearchQuery.java` | 기본·화장품·공식 검색어와 identity 정규화를 추가했습니다. |
| `ProductImageService.java` | 동일 사용자의 기존 선택 이미지를 검증 후 첫 후보로 재사용합니다. |
| `ProductImageController.java` | 현재 인증 사용자 ID를 candidate service에 전달합니다. |
| `HttpProductImageUrlVerifier.java` | URL 검증 동작을 보완했습니다. |

### 이미지 검색 테스트

- `KakaoImageSearchApiClientTest.java`
- `KakaoImageSearchProviderTest.java`
- `ProductImageServiceTest.java`

현재 테스트는 STRICT/BALANCED/RECOVERY, page 2, `isEnd`, 호출 상한, thumbnail fallback, 기존 이미지 재사용과 최대 3개 계약을 다룹니다.

### Frontend와 문서

| 파일 | 변경 내용 |
|---|---|
| `frontend/src/pages/ProductCreatePage.tsx` | 후보 1~2개와 0개 안내 문구를 정리했습니다. |
| `frontend/src/pages/ProductDetailPage.tsx` | 이미지 modal의 후보 부족 안내를 정리했습니다. |
| `README.md` | 현재 구현에 맞는 포트폴리오형 README로 확장했습니다. |
| `.gitignore` | `.codex/`, `auth.json`, `beautyshelf_backup_*.sql`을 추가했습니다. |
| `docs/DEVELOPMENT_ENVIRONMENT.md` | Windows 개발환경 복구 절차를 추가했습니다. |
| `docs/PROJECT_HANDOFF.md` | 새 세션용 간단 인수인계를 추가했습니다. |
| `docs/vscode-extensions.txt` | 현재 VS Code 확장 15개를 기록했습니다. |
| `AGENTS.md` | 저장소 작업 규칙을 추가했습니다. |
| `docs/PROJECT_STATUS.md` | 현재 상태 문서를 추가했습니다. |

### 현재 이미지 검색 단계 값

| 정책 | 값 |
|---|---:|
| 최대 후보 | 3개 |
| 최대 검색어 | 3개 |
| 검색어당 최대 page | 2 |
| 전체 Kakao 호출 | 최대 6회 |
| page size | 50 |
| 전체 document 검증 | 최대 30개 |
| 선택 시 신규 검증 | 단계당 최대 8개 |
| STRICT 최소 크기 | 짧은 변 500px |
| BALANCED 최소 크기 | 짧은 변 300px |
| RECOVERY 최소 크기 | 짧은 변 200px |
| hard 가로 비율 | 최대 3.0 |
| hard 세로 비율 | 최대 4.0 |
| redirect | 최대 2회 |
| 응답 크기 | 선언된 크기 최대 10MiB, probe 4KiB |

검색어 순서는 `브랜드 제품명`, `브랜드 제품명 화장품`, `브랜드 제품명 공식`입니다. 동일 단어와 공백을 정규화합니다.

## 8. 알려진 문제와 기술 부채

### P0 - 기존 변경 보존

현재 작업 트리가 dirty 상태입니다. 새 세션은 먼저 `git diff`를 읽고 이미지 검색 변경을 그대로 이어가야 합니다. reset, restore, clean과 history rewrite를 사용하지 않습니다.

### P1 - 이메일 인증 5분/30분 분리 미완료

`EmailVerificationCode`에는 `verifiedAt`, `signupValidUntil`, `usedAt`이 있고 V22 migration도 존재합니다. 그러나 `EmailVerificationService.getValidSignupVerification()`은 verified record를 조회한 뒤 `verificationCode.isExpired(now())`로 code `expiresAt`을 다시 검사합니다.

현재 영향:

- 5분 안에 code 인증에 성공해도 code 만료 후 회원가입하면 `인증번호가 만료되었습니다.`로 실패할 수 있습니다.
- 인증 완료 후 30분이라는 정책이 가입 단계에서 완전히 적용되지 않습니다.

완료 기준:

- code 검증에서만 5분을 사용합니다.
- 회원가입은 `signupValidUntil`과 미사용 상태를 검사합니다.
- 가입 성공과 인증 기록 소비가 하나의 transaction으로 rollback됩니다.
- 재사용, 동시 가입, 목적 분리와 frontend 타이머 테스트를 추가합니다.

### P1 - Flyway V22 통합 테스트 기대값

`StatisticsMySqlIntegrationTest`는 전체 migration 후 현재 버전을 `21`로 기대합니다. 최신 migration은 V22이므로 fresh MySQL 환경에서 실패할 수 있습니다. V19→V21 전환 자체를 검증하는 `AcquisitionEventMigrationMySqlIntegrationTest`의 범위와 구분해 수정합니다.

### P1 - Staging 외부 연동 검증

다음 기능은 실제 비밀값과 외부 서비스 환경이 필요합니다.

- Kakao OAuth Redirect URI와 Web domain
- Kakao Image Search query·quota·CDN 접근
- Kakao Chatbot Skill과 연결 코드 소비
- Resend 발신 도메인과 수신 제한
- Railway MySQL private 연결, Flyway, health check
- Vercel SPA route와 CORS

실제 Key를 코드나 문서에 넣지 않고 Railway/Kakao/Vercel에서 직접 설정합니다.

### P2 - Frontend 자동 테스트 없음

`package.json`에는 `test` script가 없고 `frontend/src`의 test/spec 파일은 0개입니다. 회원가입 타이머, 제품 상태 전이, 이미지 선택, empty state, chatbot 연결의 회귀 검증을 lint/build와 수동 확인에 의존합니다.

### P2 - 외부 이미지 URL 지속성

제품 이미지는 외부 URL을 저장합니다. 원본 사이트가 삭제하거나 hotlink를 차단하면 기존 이미지가 깨질 수 있습니다. object storage, server proxy/cache 또는 사용자 업로드를 별도 설계해야 합니다.

### P2 - Query 성능

- Product 목록에서 상세 정보를 개별 호출하는 흐름은 제품 수가 늘면 요청이 증가할 수 있습니다.
- 일부 통계와 상태 로그 계산은 운영 데이터 규모에서 query 수와 실행 계획을 점검해야 합니다.
- 변경 시 사용자 격리와 상태 로그 JOIN 중복 방지를 유지합니다.

### P3 - 시간 정책

일부 도메인은 주입한 `Clock`을 사용하지만 모든 생성·수정 시각이 통일되지는 않았습니다. Railway UTC와 Asia/Seoul 표시를 구분하고 점진적으로 공통 Clock을 적용합니다.

### Source marker

Backend·Frontend source에는 명시적인 `TODO`, `FIXME`, `HACK`, `XXX`가 없습니다. 남은 작업은 이 문서에서 관리합니다.

## 9. 검증 상태

2026-07-31에 현재 이미지 검색 변경을 포함한 상태로 다음 명령을 실행했습니다.

| 영역 | 명령 | 결과 |
|---|---|---|
| Backend | `.\gradlew.bat test` | 성공 |
| Backend | `.\gradlew.bat build` | 성공 |
| Frontend | `npm.cmd run lint` | 성공, 오류 0·경고 1 |
| Frontend | `VITE_API_BASE_URL=https://api.example.com npm run build` | 성공, 103 modules |
| Repository | `git diff --check` | 성공 |

기존 Frontend 경고:

```text
frontend/src/notifications/NotificationContext.tsx:97
react-refresh/only-export-components
```

이 경고는 새 lint 오류와 구분합니다.

MySQL 통합 테스트는 환경변수로 지정한 임시 DB에서만 실행합니다. 현재 일반 `gradlew test` 성공은 외부 MySQL 통합 profile의 실제 실행을 보장하지 않습니다.

## 10. 실행 명령

### Backend

```powershell
cd C:\projects\BeautyShelf\backend
.\gradlew.bat test
.\gradlew.bat build
.\gradlew.bat bootRun
```

- 기본 Backend port: 8080
- Health: `GET /api/health`
- Swagger: local `http://localhost:8080/swagger-ui.html`

### Frontend

```powershell
cd C:\projects\BeautyShelf\frontend
npm ci
npm.cmd run lint
npm run dev
```

Production build:

```powershell
$env:VITE_API_BASE_URL='https://api.example.com'
npm.cmd run build
```

- 개발 port: 5173
- `/api` proxy: `http://localhost:8080`
- Frontend test script: 없음

### Repository

```powershell
cd C:\projects\BeautyShelf
git diff --check
git status --short
```

## 11. 설정과 비밀파일

### 주요 설정

- `backend/src/main/resources/application.yml`
- `backend/src/main/resources/application-prod.yml`
- `backend/config/application-secret.yml.example`
- `frontend/.env.example`
- `frontend/vite.config.ts`
- `frontend/vercel.json`
- `backend/Dockerfile`

### 커밋 금지

- `backend/config/application-secret.yml`
- `backend/src/main/resources/application-secret.yml`
- `.env`, `.env.local`, 실제 `.env.*`
- `auth.json`, `.codex/`
- `beautyshelf_backup_*.sql`, DB dump와 사용자 데이터
- JWT Secret, DB password, Kakao/Resend Key와 Client Secret
- Access/Refresh Token, OAuth 인증정보, private key와 인증서

실제 비밀값은 Railway 또는 로컬 전용 설정에만 입력합니다. `VITE_` 변수는 브라우저에 공개되므로 비밀값을 사용하지 않습니다.

## 12. 다음 작업 순서

### 1. 현재 이미지 검색 변경 검토와 마무리

1. `git diff`에서 현재 변경을 읽습니다.
2. `KakaoImageSearchProvider`의 단계별 선택에서 차단 출처와 SSRF 검증이 모든 단계에 유지되는지 확인합니다.
3. page 2는 `isEnd=false`이고 후보가 부족할 때만 호출하는지 확인합니다.
4. 3개 확보 후 추가 검색·검증이 중단되는지 확인합니다.
5. 원본 실패 후 thumbnail 성공, 기존 이미지 우선, 중복 제거와 0~3개 결과 테스트를 확인합니다.
6. Backend test/build와 Frontend lint/build를 실행합니다.
7. 관련 없는 변경과 비밀파일이 없는지 `git diff --check`, `git status`로 확인합니다.

완료 기준: 기존 API와 UI 최대 3개 계약을 유지하고 mock 테스트와 전체 빌드가 통과합니다.

### 2. 이메일 인증 정책 수정

`EmailVerificationService.getValidSignupVerification()`을 `signupValidUntil`, verified, unused 기준으로 변경합니다. 회원가입 transaction과 인증 record 소비, 동시 요청, 목적 격리와 Frontend 타이머를 함께 테스트합니다.

완료 기준: code 5분이 지나도 인증 완료 후 30분 이내 가입은 성공하고, 30분 이후·소비 후 재사용은 실패합니다.

### 3. Flyway V22 통합 테스트 갱신

`StatisticsMySqlIntegrationTest`의 최신 migration 기대값을 V22와 맞춥니다. historical migration 테스트가 의도적으로 특정 버전에서 멈추는 경우 이름과 assertion을 유지합니다.

완료 기준: 새 임시 MySQL DB에서 V1→V22 migration, JPA validate와 관련 통계 테스트가 통과합니다.

### 4. Frontend 자동 테스트 기반 추가

현재 stack과 맞는 최소 테스트 구성을 선택해 인증 타이머, 이미지 후보 0~3개, ProductUnit badge와 empty state를 우선 검증합니다. 새 라이브러리는 도입 이유와 범위를 먼저 정리합니다.

### 5. Staging smoke test

Railway/Vercel/Kakao/Resend의 실제 설정은 사용자가 직접 입력합니다. 테스트 계정과 임시 데이터로 로그인, 메일, 제품 CRUD, 이미지 검색, 알림, 통계와 chatbot을 점검합니다.

## 13. 새 세션 시작 체크리스트

- [ ] `AGENTS.md`를 읽었습니다.
- [ ] `docs/PROJECT_STATUS.md`를 읽었습니다.
- [ ] `docs/DEVELOPMENT_ENVIRONMENT.md`와 `docs/PROJECT_HANDOFF.md`를 읽었습니다.
- [ ] 저장소 루트가 `C:\projects\BeautyShelf`인지 확인했습니다.
- [ ] 현재 브랜치와 `git status`를 확인했습니다.
- [ ] `git diff`와 `git diff --cached`를 확인했습니다.
- [ ] 미커밋 이미지 검색 변경을 보존했습니다.
- [ ] 실제 비밀 설정 파일을 출력하지 않았습니다.
- [ ] 시작할 작업과 검증 명령을 먼저 정리했습니다.
- [ ] commit/push는 별도 요청이 있을 때만 실행합니다.

## 14. 인수인계 메모

새 Codex 세션은 다음 순서로 시작합니다.

```text
1. 루트 AGENTS.md를 읽습니다.
2. docs/PROJECT_STATUS.md를 읽습니다.
3. Get-Location, git rev-parse --show-toplevel, git branch --show-current를 실행합니다.
4. git status, git diff, git diff --cached를 실행합니다.
5. 현재 미커밋 이미지 검색 변경을 요약합니다.
6. 다음 작업 순서 1번부터 이어갑니다.
7. 비밀값과 DB 백업은 출력하거나 커밋하지 않습니다.
8. 사용자의 명시적 요청 없이 commit/push하지 않습니다.
```