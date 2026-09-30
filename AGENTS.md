# BeautyShelf Repository Instructions

이 파일은 BeautyShelf 저장소 전체에 적용합니다. 새 Codex 세션은 작업을 시작하기 전에 이 문서와 `docs/PROJECT_STATUS.md`를 읽습니다.

## 1. 작업 시작 절차

- 작업과 관련된 변경 파일만 필요한 범위에서 `git diff -- <파일>`로 확인합니다.
- 작업 시작 시 저장소 전체 `git diff`를 무조건 출력하지 않습니다.

```powershell
Get-Location
git rev-parse --show-toplevel
git branch --show-current
git status --short
git diff --stat
git diff --cached --stat
```

- 저장소 루트가 `C:\Users\user\Documents\BeautyShelf`가 아니면 파일을 수정하지 않습니다.
- 현재 작업 트리는 미커밋 변경을 포함할 수 있습니다. 사용자가 만든 변경을 되돌리거나 덮어쓰지 않습니다.
- 변경된 파일을 먼저 읽고 기존 구현과 함께 작업합니다.
- 추정한 클래스, 필드, endpoint, 환경변수를 새로 만들지 않습니다. 실제 코드의 이름과 구조를 재사용합니다.
- 현재 상태는 `docs/PROJECT_STATUS.md`, 환경 복구는 `docs/DEVELOPMENT_ENVIRONMENT.md`, 새 세션 요약은 `docs/PROJECT_HANDOFF.md`, 배포는 `DEPLOYMENT.md`를 참고합니다.

## 2. 프로젝트 개요

BeautyShelf는 화장품의 유통기한, 개봉 후 사용기한과 실제 보유분의 상태를 관리하는 풀스택 웹 애플리케이션입니다.

- Backend: Java 21, Spring Boot 3.3.5, Spring Security, Spring Data JPA, Flyway, MySQL
- Frontend: React 18, TypeScript 5.6, Vite 5, React Router
- Authentication: JWT, 일반 로그인, Kakao OAuth
- External integration: Kakao Image Search, Kakao Chatbot, SMTP, Resend HTTPS API
- Deployment target: Railway Backend/MySQL, Vercel Frontend
- Backend build: Gradle Wrapper 8.10.2
- Frontend package manager: npm과 `package-lock.json`

## 3. 저장소 구조

```text
BeautyShelf/
├─ backend/
│  ├─ src/main/java/com/beautyshelf/
│  │  ├─ auth/           # 회원가입, 로그인, 이메일 인증, 계정 복구, Kakao OAuth
│  │  ├─ category/       # 사용자 카테고리 조회와 관리자 CRUD
│  │  ├─ chatbot/        # Kakao 연결 코드와 Skill 응답
│  │  ├─ dashboard/      # 사용자·관리자 대시보드
│  │  ├─ notification/   # 알림, 설정, scheduler
│  │  ├─ product/        # Product, ProductUnit, 상태 이력과 기한 계산
│  │  ├─ productimage/   # Kakao 검색, 출처 정책, URL 검증
│  │  ├─ security/       # JWT와 Spring Security
│  │  ├─ statistics/     # 사용 결과와 재구매 제품 통계
│  │  ├─ user/           # 프로필과 관리자 회원 관리
│  │  └─ withdrawal/     # 탈퇴와 재가입 유예
│  ├─ src/main/resources/db/migration/ # Flyway migrations
│  ├─ src/test/java/
│  └─ config/application-secret.yml.example
├─ frontend/
│  ├─ src/api/           # 공통 Fetch client와 도메인 API
│  ├─ src/auth/          # token 저장과 보호 route
│  ├─ src/components/    # 공통·도메인 UI
│  ├─ src/pages/         # 사용자·관리자 화면
│  ├─ .env.example
│  └─ vercel.json
├─ docs/
├─ DEPLOYMENT.md
└─ README.md
```

## 4. 핵심 도메인 규칙

### Product와 ProductUnit

- `Product`는 브랜드, 제품명, 카테고리, 제품 유형, 색상·호수, 개봉 후 사용 개월 수와 대표 이미지 같은 공통 정보를 관리합니다.
- `ProductUnit`은 각 보유분의 유통기한, 등록일, 개봉일, 사용 상태, 권장 사용기한 정책, 보관 위치와 메모를 관리합니다.
- 동일 Product의 여러 보유분을 하나의 수량 필드로 합치지 않습니다.
- 현재 제품 선택, D-Day 정렬과 상태 전이 로직을 변경할 때 기존 상세 화면과 알림 영향을 함께 확인합니다.

### 사용기한과 상태

- 미개봉 제품은 유통기한을 기본 기준으로 사용합니다.
- 개봉일과 개봉 후 사용 개월 수가 모두 있으면 개봉 후 만료일을 계산합니다.
- 유통기한과 개봉 후 만료일이 모두 있으면 더 빠른 날짜를 권장 사용기한으로 사용합니다.
- D-Day, 임박·만료 기준을 임의로 변경하지 않습니다.
- ProductUnit 상태는 `UNOPENED`, `IN_USE`, `FINISHED`, `DISCARDED` 흐름과 `ProductStatusLog` 이력을 유지합니다.

### AcquisitionEvent와 명시적 재구매

- 이벤트 타입은 `INITIAL`, `ADDITIONAL`, `LEGACY`입니다. `REPURCHASE` 타입을 다시 만들지 않습니다.
- 신규 Product 등록 요청은 `INITIAL`, 기존 Product에 보유분을 추가하는 요청은 `ADDITIONAL` 이벤트를 생성합니다.
- 한 번의 요청에서 생성한 여러 ProductUnit은 하나의 AcquisitionEvent에 연결합니다.
- ProductUnit 단위 `별도 재구매`는 연결 이벤트가 `ADDITIONAL`이고 `countsAsRepurchase=true`일 때만 표시합니다.
- Product 단위 `재구매 제품`은 위 조건을 만족하며 연결 ProductUnit이 존재하는 이벤트가 하나 이상일 때만 참입니다.
- 사용완료 개수, 보유 수량, 등록일 또는 ADDITIONAL 이벤트 존재만으로 재구매를 판정하지 않습니다.
- 재구매 횟수는 계산하거나 화면에 표시하지 않습니다.

### 통계

- 재구매 KPI는 명시적 재구매 조건을 만족하는 `DISTINCT Product` 수입니다.
- 사용율은 결과가 있는 보유분만 사용합니다.

```text
사용율 = FINISHED / (FINISHED + DISCARDED) × 100
```

- `UNOPENED`와 `IN_USE`는 사용율 분모에 포함하지 않습니다.
- 결과 기록이 없으면 0%로 만들지 않고 기록 없음으로 처리합니다.
- 상태 로그 JOIN으로 ProductUnit이 중복 집계되지 않도록 query를 구성합니다.

### 이메일 인증

- 인증번호 만료는 발송 후 5분입니다.
- 회원가입 허용시간은 인증 완료 후 기본 30분이며 `EMAIL_VERIFICATION_SIGNUP_VALID_MINUTES`로 설정합니다.
- `SIGNUP`과 `PASSWORD_RESET` 목적을 섞지 않습니다.
- 메일 발송 실패 후 유효한 code 또는 token이 남지 않도록 transaction과 정리 순서를 유지합니다.


### 제품 이미지 검색

- API 경로 `GET /api/product-images/candidates`와 최대 후보 3개 계약을 유지합니다.
- Kakao REST API Key는 Backend에서만 사용합니다.
- 블로그, 카페, 뉴스, 커뮤니티, 연예·화보·편집 매체 차단은 모든 선택 단계에서 유지합니다.
- localhost, 사설 IP, metadata 주소, 비이미지 Content-Type과 접근 불가능한 URL을 허용하지 않습니다.
- 낮은 품질 후보로 3개를 강제로 채우지 않습니다.
- 외부 API를 테스트할 때 실제 Kakao 호출을 자동으로 실행하지 않습니다. mock client와 verifier를 사용합니다.

## 5. Backend 작업 규칙

- 기존 Controller → Service → Repository → Entity/DTO 계층을 따릅니다.
- 사용자 소유 데이터는 항상 현재 인증 사용자 ID로 격리합니다.
- 요청 DTO에 `role`, `status`, user ID 같은 권한 상승 필드를 추가하지 않습니다.
- 변경 작업은 필요한 transaction 범위 안에서 수행하고 실패 시 데이터가 부분 저장되지 않게 합니다.
- 공통 `ApiResponse`와 기존 예외 처리 규칙을 유지합니다.
- API Key, token, 인증번호, 전체 이메일, 외부 API response body를 로그에 남기지 않습니다.
- 시간 로직은 가능하면 주입된 `Clock` 또는 기존 프로젝트 시간 정책을 사용합니다. 새 `LocalDateTime.now()` 사용 전 테스트 가능성을 확인합니다.
- 기존 Flyway migration을 수정하지 않습니다. schema 변경이 필요하면 최신 번호 다음 migration을 추가합니다.
- 운영 profile에서 JPA `ddl-auto=validate`, Flyway 활성화 정책을 유지합니다.
- MySQL 통합 테스트는 반드시 지정된 임시 DB에서만 실행하고 개발 DB에 데이터를 쓰지 않습니다.

## 6. Frontend 작업 규칙

- 실제 `App.tsx` route와 `src/api` 함수를 재사용합니다.
- API 계약을 추측해 중복 field나 endpoint를 만들지 않습니다.
- JWT 저장과 인증 처리는 기존 `authStore`와 공통 API client 흐름을 유지합니다.
- `VITE_` 변수에는 공개 가능한 값만 사용합니다.
- loading, error, completely empty, filtered empty, success 상태를 분리합니다.
- 기존 공통 `EmptyState`, Button, Card와 스타일을 우선 재사용합니다.
- 새 UI 라이브러리를 임의로 설치하지 않습니다.
- 모바일에서 가로 overflow, 세로 글자, hover 고정과 text overlap이 생기지 않게 확인합니다.
- `package.json`에는 Frontend test script가 없습니다. 존재하지 않는 테스트 명령을 문서화하지 않습니다.

## 7. 보안과 금지 파일

다음 파일과 값은 읽을 필요가 없으면 열지 않고, 내용을 출력하거나 Git에 추가하지 않습니다.

- `backend/config/application-secret.yml`
- `backend/src/main/resources/application-secret.yml`
- `.env`, `.env.local`, `.env.*` 실제 환경 파일
- `auth.json`, `.codex/`
- `beautyshelf_backup_*.sql`, DB dump와 사용자 데이터
- JWT Secret, DB 비밀번호, Kakao/Resend API Key, Client Secret
- Access Token, Refresh Token, GitHub token, OAuth 인증정보
- private key, 인증서와 keystore

예제 파일에는 placeholder만 작성합니다. 비밀 파일이 이미 추적되거나 새 비밀값이 Git 이력에 포함된 정황이 있으면 commit/push를 중단하고 먼저 보고합니다.

## 8. Git 작업 규칙

- 사용자의 명시적 요청 없이 commit 또는 push하지 않습니다.
- force push, reset, clean, history rewrite를 실행하지 않습니다.
- 기존 변경을 `git checkout --`, `git restore`, `git reset --hard`로 되돌리지 않습니다.
- staged 변경과 unstaged 변경을 구분합니다.
- commit 요청을 받으면 비밀정보와 백업 파일을 먼저 검사하고 test/build 실패 시 push하지 않습니다.
- `docs/PROJECT_STATUS.md`는 주요 기능 완료, 구조 변경, 알려진 문제 변경, 인수인계가 필요한 시점에만 갱신합니다.
- 단순 스타일 수정이나 소규모 버그 수정만으로는 불필요하게 갱신하지 않습니다.

## 9. 실행과 검증

### Backend

```powershell
cd C:\Users\user\Documents\BeautyShelf\backend
.\gradlew.bat test
.\gradlew.bat build
```

로컬 실행:

```powershell
cd C:\Users\user\Documents\BeautyShelf\backend
.\gradlew.bat bootRun
```

### Frontend

```powershell
cd C:\Users\user\Documents\BeautyShelf\frontend
npm.cmd run lint
$env:VITE_API_BASE_URL='https://api.example.com'
npm.cmd run build
```

로컬 실행:

```powershell
cd C:\Users\user\Documents\BeautyShelf\frontend
npm.cmd run dev
```
- `node_modules`가 없거나 dependency/lockfile이 변경된 경우에만 `npm ci`를 실행합니다.

### Repository

```powershell
cd C:\Users\user\Documents\BeautyShelf
git diff --check
git status --short
```

- 문서만 변경했더라도 `git diff --check`와 `git status --short`를 실행합니다.
- Backend 코드를 변경하면 Backend test/build를 실행합니다.
- Frontend 코드를 변경하면 lint/build를 실행합니다.
- 외부 서비스나 환경변수가 없어 검증하지 못한 항목은 실패로 단정하지 않고 `환경 의존으로 실행 확인 불가`로 보고합니다.

## 10. 완료 보고

완료 보고에는 다음을 간결하게 포함합니다.

- 수정 파일
- 변경한 동작과 유지한 계약
- 테스트·lint·build 결과
- 기존 경고와 새 오류 구분
- DB, 외부 서비스와 Git commit/push 변경 여부
- 남은 확인 사항


## 사용자 커뮤니케이션 언어

- 사용자에게 표시되는 모든 설명과 진행 보고는 한국어로 작성한다.
- 명령 실행 권한 또는 sandbox 외부 실행 권한을 요청할 때의 사유도 반드시 한국어로 작성한다.
- 오류 메시지, 파일명, 명령어, API 이름 등 원문 유지가 필요한 기술 식별자만 영어를 그대로 사용한다.
- 권한 요청 사유는 짧고 명확하게 설명한다.
- Codex가 직접 작성하는 권한 요청 사유, 실행 전 확인 문구, 완료 보고도 한국어를 기본으로 합니다.

### 디자인 레퍼런스 작업

- 사용자가 Figma, 스크린샷 또는 design-reference를 제공한 경우 이를 최우선 시각 기준으로 사용합니다.
- "비슷한 느낌"으로 임의 재해석하지 않고, 사용자가 동일한 구현을 요청하면 배치·폭·간격·타이포·색상·상태 UI를 최대한 동일하게 맞춥니다.
- 기존 기능/API/state 동작은 디자인 변경 때문에 임의로 제거하거나 변경하지 않습니다.
- 브라우저에서 실제 viewport를 확인할 수 있을 때는 렌더링 결과를 레퍼런스와 비교한 뒤 완료합니다.
- 실제 시각 검증을 수행하지 못했다면 완료 보고에서 검증했다고 표현하지 않고 `시각 검증 미완료`라고 명시합니다.
- Figma 예시 데이터, 임시 숫자, 존재하지 않는 backend code를 실제 데이터처럼 하드코딩하지 않습니다.