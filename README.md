# BeautyShelf

**화장품은 한눈에, 사용기한은 놓치지 않게.**

BeautyShelf tracks each bottle separately, so you can see what to use first, what you finished and what you bought again.

![Java 21](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot 3.3.5](https://img.shields.io/badge/Spring%20Boot-3.3.5-6DB33F?logo=springboot&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring%20Security-6DB33F?logo=springsecurity&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-4479A1?logo=mysql&logoColor=white)
![React 18](https://img.shields.io/badge/React-18.3-61DAFB?logo=react&logoColor=111827)
![TypeScript 5.6](https://img.shields.io/badge/TypeScript-5.6-3178C6?logo=typescript&logoColor=white)
![Vite 5](https://img.shields.io/badge/Vite-5.4-646CFF?logo=vite&logoColor=white)

[주요 기능](#주요-기능) · [핵심 설계](#핵심-설계) · [로컬 실행](#로컬-실행-방법) · [테스트](#테스트-및-빌드) · [기여 방법](#기여-방법)

## 같은 세럼 두 병, 서로 다른 사용기한

같은 날 구입한 세럼 두 병 중 한 병만 개봉했다면 어떤 제품부터 써야 할까요? BeautyShelf는 실제 보유한 한 병마다 개봉일과 상태를 기록합니다. 대시보드에서 먼저 쓸 제품을 확인하고, 사용을 마치면 사용완료 또는 폐기로 기록할 수 있습니다.

두 병 모두 유통기한이 2027년 12월 31일이고 개봉 후 사용기간이 6개월이라면 기본 정책에 따라 다음과 같이 표시합니다.

| 보유분 | 개봉일 | 권장 사용기한 | 적용 기준 |
| --- | --- | --- | --- |
| 사용 중인 세럼 | 2027-04-10 | **2027-10-10** | 개봉일로부터 6개월 |
| 미개봉 세럼 | — | **2027-12-31** | 포장에 표시된 유통기한 |

[기한 계산 코드](backend/src/main/java/com/beautyshelf/product/ProductExpirationCalculator.java)와 [경계값 테스트](backend/src/test/java/com/beautyshelf/product/ProductExpirationCalculatorTest.java)에서 날짜별 동작을 확인할 수 있습니다.

## 주요 기능

| 사용자 작업 | 동작 | 관련 테스트 |
| --- | --- | --- |
| 계정 만들기 | 이메일 인증과 약관 동의, 카카오 로그인, 계정 복구를 지원합니다. | [인증 화면](frontend/src/pages/AuthFormUx.test.tsx) |
| 제품 등록 | 제품 라벨 사진에서 Google Cloud Vision OCR로 입력 후보를 추출합니다. 브랜드와 제품명으로 대표 이미지도 검색할 수 있습니다. | [OCR 파서](backend/src/test/java/com/beautyshelf/ocr/ProductOcrParserTest.java) · [이미지 검색](backend/src/test/java/com/beautyshelf/productimage/KakaoImageSearchProviderTest.java) |
| 보유분 관리 | 미개봉, 사용 중, 사용완료, 폐기 상태를 개별 관리하고 상태 이력을 남깁니다. | [등록 이벤트](backend/src/test/java/com/beautyshelf/product/AcquisitionEventServiceTest.java) |
| 기한 확인 | 대시보드에서 우선 사용할 제품을 확인합니다. D-90, D-60, D-30, D-7, D-Day에 앱 알림을 생성합니다. | [알림 생성](backend/src/test/java/com/beautyshelf/notification/NotificationServiceTest.java) |
| 알림 설정 | 마이페이지에서 알림 시각을 선택합니다. 기한 경과 후 알림과 계속 사용할지 결정하는 안내는 함께 끌 수 있습니다. | [시간 선택기](frontend/src/components/ui/NotificationTimePicker.test.tsx) · [마이페이지](frontend/src/pages/MyPage.test.tsx) |
| 사용 결과 분석 | 월별·카테고리별 사용 결과와 사용자가 표시한 재구매 제품을 집계합니다. | [통계](backend/src/test/java/com/beautyshelf/statistics/StatisticsServiceTest.java) |
| 카카오톡에서 조회·등록 | 웹에서 발급받은 6자리 코드로 연결한 뒤 제품 목록, 임박·만료 제품을 조회하거나 간편 등록할 수 있습니다. | [챗봇 명령](backend/src/test/java/com/beautyshelf/chatbot/KakaoChatbotServiceTest.java) |

관리자는 회원 상태와 카테고리를 관리하고 서비스 지표와 OCR 사용량을 확인할 수 있습니다.

## 핵심 설계

### Product와 ProductUnit 분리

`Product`는 사용자, 카테고리, 제품 유형, 브랜드, 제품명, 색상·호수, 개봉 후 사용 개월 수와 대표 이미지 같은 공통 정보를 관리합니다. `ProductUnit`은 각 보유분의 유통기한, 등록일, 개봉일, 사용 상태, 사용기한 정책, 보관 위치와 메모를 관리합니다.

한 번의 등록 요청에서 생성한 ProductUnit은 하나의 `AcquisitionEvent`로 묶습니다. 신규 제품은 `INITIAL`, 기존 제품 추가는 `ADDITIONAL`, 이벤트 도입 이전 데이터는 `LEGACY`로 관리합니다. 한 요청의 수량이 여러 개여도 이벤트는 하나만 생성하며 마지막 ProductUnit 삭제로 이벤트가 비면 해당 이벤트도 정리합니다.

### 사용기한 계산

```text
개봉 후 만료일 = 개봉일 + 개봉 후 사용 가능 개월 수

기본 권장 사용기한 = 유통기한과 개봉 후 만료일 중 존재하는 날짜의 최솟값
D-Day = 권장 사용기한 - 오늘
```

미개봉 제품은 유통기한을 기준으로 계산합니다. 유통기한을 따르도록 명시한 보유분은 해당 날짜가 있으면 그 값을 우선합니다. 개봉일 또는 개봉 후 사용 개월 수가 없으면 개봉 후 만료일을 만들지 않습니다. D-Day가 0일부터 30일까지면 임박, 0일 미만이면 만료로 분류합니다.

### 재구매 판정

재구매는 등록 날짜로 자동 판정하지 않습니다. 기존 제품에 보유분을 추가할 때 사용자가 명시적으로 체크한 요청만 재구매로 처리합니다.

```text
재구매 제품 =
  AcquisitionEvent.type == ADDITIONAL
  && countsAsRepurchase == true
  && 연결된 ProductUnit이 1개 이상 존재
```

같은 날 여러 번 추가해도 각 요청은 별도 ADDITIONAL 이벤트로 저장합니다. 통계는 조건을 만족하는 서로 다른 Product ID를 집계합니다.

### 사용률 계산

사용률은 `사용완료 수 ÷ (사용완료 수 + 폐기 수) × 100`입니다. 아직 결과가 정해지지 않은 미개봉·사용 중 보유분은 제외합니다. 결과가 하나도 없으면 기록 없음으로 표시합니다.

## 이미지 검색 품질 개선

### 문제와 원인

카카오 검색 상위 결과에 상품 이미지뿐 아니라 인물 사진, 연예인 화보, 뉴스 기사, 뷰티 매거진과 커뮤니티 이미지가 포함됐습니다. 일반 웹 이미지 검색 순위는 상품 적합성과 외부 접근 가능성을 보장하지 않으며, 품질 조건을 모두 하드 필터로 적용하면 정상 쇼핑몰 이미지까지 사라졌습니다.

### 개선 내용

제품과 직접 관련 없는 화보 이미지 유입을 막기 위해 W Korea, Vogue, Elle, Cosmopolitan, Marie Claire, Allure, GQ 등의 편집 매체를 차단 출처로 분류했습니다. 네이버 블로그·카페·포스트, 티스토리, 다음 카페·뉴스와 주요 커뮤니티도 모든 단계에서 제외합니다.

올리브영과 아모레몰 같은 신뢰 판매처, 공식·공식몰·상품 페이지 신호에는 높은 점수를 부여합니다. 신뢰 도메인이 아니라는 이유만으로 일반 쇼핑몰 이미지를 제거하지 않고 우선순위에만 반영합니다.

| 단계 | 최소 크기 | 출처·비율 정책 | 목적 |
|---|---:|---|---|
| STRICT | 짧은 변 500px | 신뢰 출처 또는 공식·판매 신호와 제품형 비율을 요구합니다. | 고품질 후보를 우선합니다. |
| BALANCED | 짧은 변 300px | 차단되지 않은 일반 출처와 완화된 비율을 허용합니다. | 정상 쇼핑몰 후보를 확보합니다. |
| RECOVERY | 짧은 변 200px | 보안 검증과 극단적 비율 제한을 유지합니다. | 안전한 최소 후보를 복구합니다. |

- 검색어는 최대 3개, 검색어별 페이지는 최대 2개, 전체 Kakao 호출은 최대 6회로 제한합니다.
- 후보 3개를 확보하면 추가 검색과 검증을 중단합니다.
- 유효 후보가 1~2개뿐이면 낮은 품질 이미지로 3개를 강제로 채우지 않습니다.
- 원본 URL이 실패하면 thumbnail URL을 검증하고 동일 URL을 제거합니다.
- 같은 사용자가 동일 브랜드·제품명에 선택한 기존 이미지가 유효하면 첫 후보로 재사용합니다.
- localhost·사설 IP·metadata host를 차단하고 redirect 2회, 연결 3초, 응답 5초 제한을 적용합니다.

### 개선 결과와 한계

상품과 관련 없는 인물·화보·커뮤니티 출처의 노출을 줄이고 공식몰과 판매 페이지 이미지를 우선하도록 개선했습니다. 깨진 원본 대신 접근 가능한 thumbnail을 사용할 수 있으며 보안 필터를 유지하면서 일반 쇼핑몰 후보를 복구합니다.

외부 검색 API의 결과 품질과 원본 사이트 정책에는 계속 영향을 받습니다. 원본 이미지 변경·삭제 시 저장한 URL이 깨질 수 있으며 자체 이미지 저장소와 검색 cache는 아직 적용하지 않았습니다.

---

## 기술 스택

| 구분 | 기술 | 사용 목적 |
|---|---|---|
| Backend | Java 21, Spring Boot 3.3.5 | REST API와 도메인 로직을 구현합니다. |
| Security | Spring Security, JWT 0.12.6, BCrypt | stateless 인증, 권한과 비밀번호를 보호합니다. |
| ORM | Spring Data JPA | 엔티티 관계, repository와 projection을 구성합니다. |
| Database | MySQL, Flyway | 데이터를 저장하고 V1–V36 스키마를 관리합니다. |
| Frontend | React 18.3, TypeScript 5.6, React Router 6 | SPA 화면과 보호 라우트를 구성합니다. |
| Build | Gradle, Vite 5.4, npm | Backend jar와 Frontend dist를 빌드합니다. |
| External API | Kakao OAuth, Image Search, Chatbot | 로그인, 이미지 후보와 챗봇을 제공합니다. |
| Email | Gmail API | 인증 메일을 HTTPS API로 발송합니다. |
| API Docs | springdoc OpenAPI 2.6 | 개발 환경에서 Swagger UI를 제공합니다. |
| Test | JUnit 5, Spring Boot Test, Security Test, Vitest, Node.js | 서비스, 보안과 migration을 검증합니다. |
| Deployment | Docker, Railway, Vercel | Java 21 container와 React SPA 배포를 구성합니다. |

---

## 시스템 아키텍처

```mermaid
flowchart LR
    User["사용자"] --> Frontend["React Frontend"]
    Frontend -->|"Fetch + JWT"| Backend["Spring Boot REST API"]
    Backend --> Security["Spring Security"]
    Backend --> Database[("MySQL")]
    Backend --> Kakao["Kakao OAuth / Image Search"]
    Chatbot["KakaoTalk Skill"] --> Backend
    Backend --> OCR["Google Cloud Vision"]
    Backend --> Mail["Gmail API"]
    Scheduler["Notification Scheduler"] --> Database
```

1. React 화면의 Fetch 기반 공통 client가 Spring Boot API를 호출합니다.
2. 인증 요청에는 localStorage의 JWT를 Bearer Token으로 포함합니다.
3. Spring Security가 JWT, 사용자 상태와 권한을 검사합니다.
4. Service가 소유권, 상태 전이와 비즈니스 정책을 처리합니다.
5. Repository가 MySQL을 조회하거나 변경하고 공통 `ApiResponse`로 결과를 반환합니다.
6. 이미지, OAuth, 챗봇과 메일 기능은 Backend 전용 외부 client를 사용합니다.

제품 대표 이미지는 바이너리가 아니라 외부 이미지 URL과 출처 정보를 MySQL에 저장합니다.

---

## 프로젝트 구조

```text
BeautyShelf/
├─ backend/
│  ├─ src/main/java/com/beautyshelf/
│  │  ├─ auth/            # 인증, 이메일, Kakao, 계정 복구
│  │  ├─ category/        # 카테고리
│  │  ├─ chatbot/         # Kakao 연결과 Skill
│  │  ├─ dashboard/       # 사용자·관리자 대시보드
│  │  ├─ notification/    # 알림과 scheduler
│  │  ├─ ocr/             # 제품 라벨 인식과 사용량 관리
│  │  ├─ product/         # 제품, 보유 단위, 기한과 상태
│  │  ├─ productimage/    # Kakao 검색, 출처 정책, URL 검증
│  │  ├─ security/        # JWT와 Spring Security
│  │  ├─ statistics/      # 사용 결과 통계
│  │  ├─ user/            # 사용자·관리자 회원 관리
│  │  └─ withdrawal/      # 탈퇴와 재가입 유예
│  ├─ src/main/resources/db/migration/ # Flyway V1–V36
│  ├─ src/test/java/
│  ├─ config/application-secret.yml.example
│  └─ Dockerfile
├─ frontend/
│  ├─ src/api/            # Fetch API 모듈
│  ├─ src/auth/           # 인증 저장소와 보호 라우트
│  ├─ src/components/     # 공통 UI와 도메인 컴포넌트
│  ├─ src/pages/          # 사용자·관리자 화면
│  ├─ .env.example
│  └─ vercel.json
├─ DEPLOYMENT.md
└─ README.md
```

---

## 주요 API

| 메서드 | 경로 | 동작 |
| --- | --- | --- |
| GET | `/api/health` | 서버 상태 확인 |
| POST | `/api/product-ocr/analyze` | 제품 사진 분석 |
| GET | `/api/product-images/candidates` | 대표 이미지 후보 최대 3개 검색 |
| PATCH | `/api/users/me/notification-settings` | 기한 경과 후 알림과 알림 시각 저장 |
| POST | `/api/chatbot/kakao/connection-code` | 챗봇 연결 코드 발급 |

전체 API는 로컬 서버 실행 후 [Swagger UI](http://localhost:8080/swagger-ui.html)에서 확인할 수 있습니다.

## 로컬 실행 방법

### 사전 준비

- JDK 21
- Node.js와 npm
- MySQL
- Kakao 기능을 사용할 경우 Kakao REST API Key와 Client Secret
- 이메일 인증을 사용할 경우 Gmail API OAuth 설정

### 저장소와 데이터베이스

```bash
git clone --branch redesign/figma https://github.com/SangEunHong/BeautyShelf.git
cd BeautyShelf
```

```sql
CREATE DATABASE beautyshelf
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

### Backend 비밀 설정

[application.yml](backend/src/main/resources/application.yml)을 기준으로 실행 환경에 `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`(최소 32바이트), `ACCOUNT_WITHDRAWAL_HMAC_SECRET`(최소 32자)을 설정합니다. 두 비밀값은 각각 별도로 생성하세요. 기본 DB 주소는 `localhost:3306/beautyshelf`입니다. 처음 실행하면 Flyway가 스키마를 구성하므로 빈 로컬 DB를 사용하세요.

이메일 인증에는 Gmail API, 라벨 인식에는 Google Cloud Vision, 카카오 연동에는 해당 서비스의 인증 정보가 필요합니다. 외부 연동 없이 시작하려면 [테스트 및 빌드](#테스트-및-빌드)의 단위 테스트를 먼저 실행하세요.

### Backend 실행

```powershell
cd backend
.\gradlew.bat bootRun
```

macOS와 Linux에서는 `./gradlew bootRun`을 사용합니다.

- Backend: `http://localhost:8080`
- Health: `http://localhost:8080/api/health`
- Swagger UI: `http://localhost:8080/swagger-ui.html`

### Frontend 실행

`frontend/.env.local`을 생성합니다.

```dotenv
VITE_API_BASE_URL=http://localhost:8080
```

```bash
cd frontend
npm ci
npm run dev
```

Frontend는 기본 Vite 주소인 `http://localhost:5173`에서 실행합니다.

---

## 환경변수

| 변수 | 용도 |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | local MySQL 연결을 설정합니다. |
| `JWT_SECRET`, `JWT_EXPIRATION_MILLIS` | JWT 서명과 만료시간을 설정합니다. |
| `ACCOUNT_WITHDRAWAL_HMAC_SECRET` | 탈퇴 식별자 HMAC에 사용합니다. |
| `FRONTEND_ORIGIN` | CORS 허용 origin을 설정합니다. |
| `KAKAO_REST_API_KEY`, `KAKAO_CLIENT_SECRET` | Kakao OAuth와 이미지 검색에 사용합니다. |
| `KAKAO_REDIRECT_URI` | Kakao callback 주소를 설정합니다. |
| `KAKAO_CHATBOT_SKILL_SECRET` | 카카오 Skill 요청을 검증합니다. |
| `KAKAO_CHATBOT_CHANNEL_URL` | 챗봇 채널 주소를 설정합니다. |
| `GMAIL_CLIENT_ID`, `GMAIL_CLIENT_SECRET`, `GMAIL_REFRESH_TOKEN` | Gmail API OAuth 인증에 사용합니다. |
| `GMAIL_FROM_EMAIL`, `GMAIL_FROM_NAME` | Gmail API 발신 정보를 설정합니다. |
| `EMAIL_VERIFICATION_SIGNUP_VALID_MINUTES` | 인증 완료 후 가입 허용시간을 설정하며 기본값은 30분입니다. |
| `ADMIN_BOOTSTRAP_ENABLED`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` | 초기 관리자 생성을 설정합니다. |
| `VITE_API_BASE_URL` | 브라우저가 호출할 Backend 주소를 설정합니다. |

Railway 운영 profile은 `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`와 `PORT`를 사용합니다. `VITE_` 변수는 브라우저에 공개되므로 비밀값을 저장하지 않습니다.

---

## 테스트 및 빌드

외부 서비스 설정 없이 기한 계산과 등록 규칙부터 확인하려면 `backend`에서 아래 명령을 실행합니다.

```powershell
.\gradlew.bat test --tests '*ProductExpirationCalculatorTest' --tests '*AcquisitionEventServiceTest'
```

전체 백엔드 검증에는 `.\gradlew.bat test`와 `.\gradlew.bat build`를 사용합니다. MySQL 통합 테스트는 별도의 일회용 테스트 DB에서만 실행하세요.

프론트엔드는 `frontend`에서 Vitest와 Node 테스트를 분리해 실행합니다. 빌드에는 TypeScript 검사도 포함됩니다.

```bash
npx vitest run src
node --test tests/kakaoOAuthState.test.mjs
npm run lint
npm run build
```

## 배포 구성

- Frontend는 Vercel에서 `frontend`를 Root Directory로 사용하며 `vercel.json`이 SPA rewrite를 처리합니다.
- Backend는 Railway에서 `backend`를 Root Directory로 사용하며 Java 21 multi-stage Dockerfile로 실행합니다.
- Railway MySQL private 연결과 Flyway migration, JPA `validate`를 사용합니다.
- Health check 경로는 `/api/health`입니다.
- 운영 Swagger는 기본 비활성화하고 설정한 Frontend origin만 CORS로 허용합니다.

자세한 배포 순서는 [DEPLOYMENT.md](DEPLOYMENT.md)에 정리했습니다.

---

## 기여 방법

[이슈](https://github.com/SangEunHong/BeautyShelf/issues)에 재현 단계와 기대 결과, 실제 결과를 남겨 주세요. 모바일 문제라면 브라우저와 화면 너비도 알려 주세요. 스크린샷과 로그에서 개인 정보와 인증 정보를 지워 주세요.

처음 기여할 때는 다음과 같이 작은 테스트부터 시작할 수 있습니다.

- **기한 계산** — 월말 개봉일과 윤년 등 날짜 경계 조건을 확인합니다.
- **OCR** — 가상의 제품 라벨로 날짜 표기가 다른 사례를 재현합니다.
- **모바일 접근성** — 키보드로 시간 선택기를 열고 닫을 때 포커스가 돌아오는지 확인합니다.

`redesign/figma`에서 작업 브랜치를 만들고 `redesign/figma`를 대상으로 Pull Request를 열어 주세요. 변경한 동작과 실행한 테스트를 적어 주세요. 외부 API는 모의 응답으로 대체하고 실제 사용자 데이터는 테스트에 사용하지 않습니다.

## 보안 안내

- `backend/config/application-secret.yml`, `.env*`, private key와 인증서는 Git에 포함하지 않습니다.
- 실제 비밀값 대신 `application-secret.yml.example`과 `.env.example`을 사용합니다.
- Kakao Client Secret, JWT Secret, DB 비밀번호와 Gmail OAuth 비밀값은 Backend 환경에만 저장합니다.
- 외부 이미지 주소는 SSRF와 Content-Type 검증을 통과한 경우에만 등록합니다.
