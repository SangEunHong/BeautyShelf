# BeautyShelf

> 화장품의 유통기한, 개봉 후 사용기한과 개별 보유 상태를 관리하는 풀스택 웹 애플리케이션입니다.

![Java 21](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot 3.3.5](https://img.shields.io/badge/Spring%20Boot-3.3.5-6DB33F?logo=springboot&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring%20Security-6DB33F?logo=springsecurity&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-4479A1?logo=mysql&logoColor=white)
![React 18](https://img.shields.io/badge/React-18.3-61DAFB?logo=react&logoColor=111827)
![TypeScript 5.6](https://img.shields.io/badge/TypeScript-5.6-3178C6?logo=typescript&logoColor=white)
![Vite 5](https://img.shields.io/badge/Vite-5.4-646CFF?logo=vite&logoColor=white)
![Status](https://img.shields.io/badge/status-stabilizing-7C3AED)

## 목차

- [프로젝트 소개](#프로젝트-소개)
- [개발 배경](#개발-배경)
- [주요 기능](#주요-기능)
- [핵심 설계](#핵심-설계)
- [이미지 검색 품질 개선](#이미지-검색-품질-개선)
- [기술 스택](#기술-스택)
- [시스템 아키텍처](#시스템-아키텍처)
- [프로젝트 구조](#프로젝트-구조)
- [주요 API](#주요-api)
- [로컬 실행 방법](#로컬-실행-방법)
- [환경변수](#환경변수)
- [테스트 및 빌드](#테스트-및-빌드)
- [현재 개발 현황](#현재-개발-현황)
- [트러블슈팅](#트러블슈팅)
- [향후 개발 계획](#향후-개발-계획)

---

## 프로젝트 소개

BeautyShelf는 여러 화장품의 유통기한과 개봉 후 사용기한을 한곳에서 관리하는 서비스입니다. 사용자는 보유 제품을 미개봉, 사용 중, 사용완료, 폐기 상태로 관리하고 대시보드와 알림에서 먼저 사용해야 할 제품을 확인할 수 있습니다.

같은 제품을 여러 개 보유하더라도 각 보유분의 유통기한과 개봉일은 서로 다를 수 있습니다. 브랜드, 제품명, 카테고리와 같은 공통 정보는 `Product`에서 관리하고, 유통기한, 개봉일, 사용 상태와 보관 위치는 `ProductUnit`에서 개별 관리하도록 설계했습니다.

일반 로그인과 카카오 로그인, 제품 관리, 기한 계산, 알림, 통계, 카카오톡 챗봇과 관리자 기능을 제공합니다. 제품 등록 과정에서는 카카오 이미지 검색 결과를 필터링해 최대 3개의 후보를 제공하고, 사용자가 입력한 외부 이미지 주소도 안전하게 검증합니다.

## 개발 배경

화장품은 용기에 표시된 유통기한뿐 아니라 개봉 후 사용 가능 기간도 함께 고려해야 합니다. 같은 제품을 여러 개 구입하면 각 제품의 유통기한과 개봉 시점이 달라지고, 보유량이 많아질수록 어떤 제품을 먼저 사용해야 하는지 직접 비교하기 어려워집니다.

BeautyShelf는 다음과 같은 불편을 줄이기 위해 개발했습니다.

- 제품 공통 정보와 실제 보유 제품을 분리해 동일 제품을 개별 관리합니다.
- 유통기한과 개봉일을 바탕으로 실제 권장 사용기한과 D-Day를 계산합니다.
- 기한이 임박하거나 만료된 제품을 대시보드와 알림에서 빠르게 찾습니다.
- 브랜드와 제품명으로 대표 이미지 후보를 검색해 등록 과정을 단순화합니다.
- 사용완료, 폐기와 명시적 재구매 기록을 제품 화면과 통계에 연결합니다.

---

## 주요 기능

### 사용자 및 인증

- 이메일 인증과 약관 동의를 포함한 일반 회원가입을 제공합니다.
- BCrypt 비밀번호 검증 후 JWT Access Token을 발급합니다.
- Kakao OAuth 로그인과 기존 계정 연결·해제를 지원합니다.
- 아이디 찾기, 비밀번호 재설정, 프로필·비밀번호·알림 설정과 회원 탈퇴를 제공합니다.
- 보호 라우트와 `ADMIN` 권한을 Frontend와 Backend에서 각각 검사합니다.

### 제품과 기한 관리

- 카테고리, 제품 유형, 브랜드, 제품명, 색상·호수, 가격과 메모를 관리합니다.
- 하나의 Product에 여러 ProductUnit을 연결해 동일 제품을 개별 관리합니다.
- 각 보유 제품을 미개봉, 사용 중, 사용완료, 폐기 상태로 관리하고 상태 이력을 저장합니다.
- 개봉일과 개봉 후 사용 가능 개월 수로 개봉 후 만료일을 계산합니다.
- 유통기한과 개봉 후 만료일 중 더 빠른 날짜를 권장 사용기한으로 사용합니다.
- 권장 사용기한이 30일 이내면 임박, 이미 지났으면 만료로 표시합니다.

### 이미지 기능

- 브랜드와 제품명으로 Kakao Image Search API를 호출해 최대 3개의 후보를 제공합니다.
- 출처 신뢰도, 공식몰·상품 페이지 신호, HTTPS, 크기와 비율을 점수에 반영합니다.
- 블로그, 카페, 뉴스, 커뮤니티와 패션 화보 출처를 제외합니다.
- HTTP 상태, `Content-Type`, redirect, 응답 크기와 사설 주소를 검증합니다.
- 원본 이미지가 실패하면 thumbnail URL을 검증합니다.
- 이미지 파일 자체의 외부 주소를 직접 등록할 수 있습니다. 직접 파일 업로드 기능은 제공하지 않습니다.

### 대시보드·알림·통계

- 대시보드에서 보유 현황, 기한 분포, 우선 사용 제품, 최근 제품과 알림을 제공합니다.
- 사용자별 설정 시각에 임박·만료 알림을 생성하고 읽음과 사용기한 결정을 관리합니다.
- 사용완료, 폐기, 재구매 제품 수와 현재 보유 비율을 제공합니다.
- 제품별, 월별, 카테고리별 사용 결과와 사용율을 표시합니다.
- 전체 데이터가 없는 상태와 필터 결과만 없는 상태를 구분한 empty state를 제공합니다.

### 재구매·챗봇·관리자

- 구매 날짜나 수량으로 재구매를 추정하지 않고 사용자가 표시한 추가 등록 요청만 재구매로 처리합니다.
- 웹에서 6자리 코드를 발급하고 카카오톡에 `연결 ABC123` 형식으로 입력해 챗봇 계정을 연결합니다.
- 챗봇에서 제품 목록, 사용 중, 임박·만료 제품 조회와 간편 등록을 제공합니다.
- 관리자는 회원 상태, 카테고리와 서비스 지표를 관리합니다.

---

## 핵심 설계

### Product와 ProductUnit 분리

`Product`는 사용자, 카테고리, 제품 유형, 브랜드, 제품명, 색상·호수, 개봉 후 사용 개월 수와 대표 이미지 같은 공통 정보를 관리합니다. `ProductUnit`은 각 보유분의 유통기한, 등록일, 개봉일, 사용 상태, 사용기한 정책, 보관 위치와 메모를 관리합니다.

한 번의 등록 요청에서 생성한 ProductUnit은 하나의 `AcquisitionEvent`로 묶습니다. 신규 제품은 `INITIAL`, 기존 제품 추가는 `ADDITIONAL`, 이벤트 도입 이전 데이터는 `LEGACY`로 관리합니다. 한 요청의 수량이 여러 개여도 이벤트는 하나만 생성하며 마지막 ProductUnit 삭제로 이벤트가 비면 해당 이벤트도 정리합니다.

### 사용기한 계산

```text
개봉 후 만료일 = 개봉일 + 개봉 후 사용 가능 개월 수

기본 권장 사용기한 =
  개봉 후 만료일이 존재하고 유통기한보다 빠른 경우: 개봉 후 만료일
  그 외: 유통기한

D-Day = 권장 사용기한 - 오늘
```

미개봉 제품은 유통기한을 기준으로 계산합니다. 개봉일 또는 개봉 후 사용 개월 수가 없으면 개봉 후 만료일을 만들지 않습니다. D-Day가 0일부터 30일까지면 임박, 0일 미만이면 만료로 분류합니다.

### 재구매 판정

재구매는 등록 날짜로 자동 판정하지 않습니다. 기존 제품에 보유분을 추가할 때 사용자가 명시적으로 체크한 요청만 재구매로 처리합니다.

```text
재구매 제품 =
  AcquisitionEvent.type == ADDITIONAL
  && countsAsRepurchase == true
  && 연결된 ProductUnit이 1개 이상 존재
```

같은 날 여러 번 추가해도 각 요청은 별도 ADDITIONAL 이벤트로 저장합니다. 통계는 조건을 만족하는 서로 다른 Product ID를 집계합니다.

---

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
| Database | MySQL, Flyway | 데이터를 저장하고 V1~V22 schema를 관리합니다. |
| Frontend | React 18.3, TypeScript 5.6, React Router 6 | SPA 화면과 보호 라우트를 구성합니다. |
| Build | Gradle, Vite 5.4, npm | Backend jar와 Frontend dist를 빌드합니다. |
| External API | Kakao OAuth, Image Search, Chatbot | 로그인, 이미지 후보와 챗봇을 제공합니다. |
| Email | JavaMailSender, Resend HTTPS API | local SMTP와 운영 이메일 발송을 분리합니다. |
| API Docs | springdoc OpenAPI 2.6 | 개발 환경에서 Swagger UI를 제공합니다. |
| Test | JUnit 5, Spring Boot Test, Security Test | 서비스, 보안과 migration을 검증합니다. |
| Deployment | Docker, Railway, Vercel | Java 21 container와 React SPA 배포를 구성합니다. |

---

## 시스템 아키텍처

```mermaid
flowchart LR
    User["사용자"] --> Frontend["React Frontend"]
    Frontend -->|"Fetch + JWT"| Backend["Spring Boot REST API"]
    Backend --> Security["Spring Security"]
    Backend --> Database[("MySQL")]
    Backend --> Kakao["Kakao OAuth / Image / Chatbot"]
    Backend --> Mail["SMTP / Resend"]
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
│  │  ├─ product/         # 제품, 보유 단위, 기한과 상태
│  │  ├─ productimage/    # Kakao 검색, 출처 정책, URL 검증
│  │  ├─ security/        # JWT와 Spring Security
│  │  ├─ statistics/      # 사용 결과 통계
│  │  ├─ user/            # 사용자·관리자 회원 관리
│  │  └─ withdrawal/      # 탈퇴와 재가입 유예
│  ├─ src/main/resources/db/migration/ # Flyway V1~V22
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

| 영역 | Method | Endpoint | 설명 |
|---|---|---|---|
| Auth | POST | `/api/auth/signup`, `/login` | 회원가입과 JWT 로그인을 처리합니다. |
| Auth | POST | `/api/auth/email-verification/send`, `/verify` | 이메일 인증코드를 발송·검증합니다. |
| Kakao | GET/POST | `/api/auth/kakao/**` | 로그인, callback과 계정 연결을 처리합니다. |
| Product | POST/GET/PATCH/DELETE | `/api/products/**` | 제품과 보유 단위를 관리합니다. |
| ProductUnit | PATCH | `/api/product-units/{unitId}/open`, `/finish`, `/discard` | 상태 전이를 처리합니다. |
| Image | GET/POST | `/api/product-images/**` | 후보 검색과 직접 주소 검증을 처리합니다. |
| Dashboard | GET | `/api/dashboard` | 보유 현황과 우선 사용 제품을 반환합니다. |
| Notification | GET/PATCH | `/api/notifications/**` | 알림 조회, 읽음과 기한 결정을 처리합니다. |
| Statistics | GET | `/api/statistics/**` | 요약·제품·월별·카테고리 통계를 반환합니다. |
| Chatbot | POST/GET | `/api/chatbot/kakao/**` | 연결 코드, Skill과 채널 URL을 처리합니다. |
| User | GET/PATCH/POST | `/api/users/me/**` | 프로필, 설정, 비밀번호와 탈퇴를 처리합니다. |
| Admin | GET/POST/PATCH/DELETE | `/api/admin/**` | 회원, 카테고리와 지표를 관리합니다. |
| Public | GET | `/api/categories`, `/api/health` | 카테고리와 health 상태를 반환합니다. |

개발 환경에서는 `http://localhost:8080/swagger-ui.html`에서 상세 API 문서를 제공합니다.

---

## 로컬 실행 방법

### 사전 준비

- JDK 21
- Node.js와 npm
- MySQL
- Kakao 기능을 사용할 경우 Kakao REST API Key와 Client Secret
- local 이메일 인증을 사용할 경우 SMTP 계정

### 저장소와 데이터베이스

```bash
git clone https://github.com/SangEunHong/BeautyShelf.git
cd BeautyShelf
```

```sql
CREATE DATABASE beautyshelf
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

### Backend 비밀 설정

실제 비밀값은 Git에 저장하지 않습니다.

```powershell
Copy-Item backend/config/application-secret.yml.example backend/config/application-secret.yml
```

`application-secret.yml`에 local DB, JWT, 계정 탈퇴 HMAC, Kakao와 SMTP 값을 입력합니다.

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
npm install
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
| `KAKAO_CHATBOT_CHANNEL_URL` | 챗봇 채널 주소를 설정합니다. |
| `EMAIL_PROVIDER` | local 기본 `smtp`, 운영 기본 `resend`를 선택합니다. |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | SMTP 연결에 사용합니다. |
| `MAIL_FROM`, `MAIL_FROM_NAME` | SMTP 발신 정보를 설정합니다. |
| `RESEND_API_KEY`, `RESEND_FROM_EMAIL`, `RESEND_FROM_NAME` | Resend 발송에 사용합니다. |
| `EMAIL_VERIFICATION_SIGNUP_VALID_MINUTES` | 인증 완료 후 가입 허용시간을 설정하며 기본값은 30분입니다. |
| `ADMIN_BOOTSTRAP_ENABLED`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` | 초기 관리자 생성을 설정합니다. |
| `VITE_API_BASE_URL` | 브라우저가 호출할 Backend 주소를 설정합니다. |

Railway 운영 profile은 `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`와 `PORT`를 사용합니다. `VITE_` 변수는 브라우저에 공개되므로 비밀값을 저장하지 않습니다.

---

## 테스트 및 빌드

```powershell
cd backend
.\gradlew.bat test
.\gradlew.bat build
```

```powershell
cd frontend
npm.cmd run lint
$env:VITE_API_BASE_URL='https://api.example.com'
npm.cmd run build
```

현재 작업 트리에서 Backend test/build와 Frontend lint/build가 성공합니다. Frontend lint에는 `NotificationContext.tsx`의 Fast Refresh warning 1건이 남아 있으며 오류는 없습니다.

Backend에는 인증, 보안, 제품 기한, AcquisitionEvent, 알림, 통계, 챗봇, 이미지 검색과 MySQL migration 테스트를 구성했습니다. Frontend 자동 테스트는 아직 구성하지 않았습니다.

---

## 배포 구성

- Frontend는 Vercel에서 `frontend`를 Root Directory로 사용하며 `vercel.json`이 SPA rewrite를 처리합니다.
- Backend는 Railway에서 `backend`를 Root Directory로 사용하며 Java 21 multi-stage Dockerfile로 실행합니다.
- Railway MySQL private 연결과 Flyway migration, JPA `validate`를 사용합니다.
- Health check 경로는 `/api/health`입니다.
- 운영 Swagger는 기본 비활성화하고 설정한 Frontend origin만 CORS로 허용합니다.

자세한 배포 순서는 [DEPLOYMENT.md](DEPLOYMENT.md)에 정리했습니다.

---

## 현재 개발 현황

| 영역 | 상태 | 내용 |
|---|---|---|
| 인증·사용자 | 일부 보완 | 일반·Kakao 로그인, 복구와 마이페이지를 구현했습니다. 가입 유효시간 검증을 보완할 예정입니다. |
| 제품·기한 | 완료 | 다중 보유, 상태 전이, 권장 사용기한과 D-Day를 구현했습니다. |
| 명시적 재구매 | 완료 | ADDITIONAL 이벤트 flag를 제품·unit·통계에 반영합니다. |
| 이미지 검색 | 개발 중 | 출처 필터와 URL 검증을 구현했으며 단계적 완화를 개선하고 있습니다. |
| 대시보드·알림·통계 | 완료 | 보유 흐름, 임박 알림과 사용 결과 통계를 제공합니다. |
| 챗봇·관리자 | 완료 | Kakao 연결·조회와 회원·카테고리 관리를 제공합니다. |
| Backend 테스트 | 완료 | 현재 test와 build가 성공합니다. |
| Frontend 테스트 | 미구현 | lint와 build를 사용하며 자동 UI 테스트를 추가할 예정입니다. |
| 배포 | 준비 | 코드와 문서를 구성했으며 실제 staging 검증이 남아 있습니다. |

현재 `main` 브랜치의 최신 커밋 이후 이미지 검색 단계적 완화, page 2 검색, thumbnail fallback과 기존 선택 이미지 재사용을 미커밋 상태로 개선하고 있습니다.

---

## 트러블슈팅

### Spring Bean 생성자 모호성

Railway에서 이미지 검색 client의 운영 생성자와 테스트 생성자 중 Spring이 사용할 생성자를 선택하지 못했습니다. 운영 생성자 하나에만 `@Autowired`를 지정해 context 시작 실패를 해결했습니다.

### 이미지 검색의 화보·뉴스 이미지

편집 매체가 일반 출처로 분류되어 인물·화보 이미지가 노출됐습니다. collection, 사이트명과 host를 함께 정규화하고 편집 매체·커뮤니티 차단과 공식몰 가중치를 적용했습니다.

### 필터 강화 후 후보 부족

품질 기준을 모두 하드 필터로 사용하면서 정상 쇼핑몰 결과까지 제거됐습니다. 보안 조건은 하드 제외로 유지하고 신뢰도·크기·비율은 STRICT, BALANCED, RECOVERY 단계와 점수로 분리했습니다.

### Railway SMTP 지연

운영 환경에서 SMTP 연결 대기 후 이메일 인증 요청이 실패했습니다. `EmailSender` 인터페이스로 local SMTP와 운영 Resend HTTPS API를 분리하고 명시적 timeout을 적용했습니다.

### 챗봇 연결 안내 중복

연결 코드 누락과 미연결 조회 분기에 다른 안내가 하드코딩되어 있었습니다. 공통 연결 안내 메서드를 적용해 `연결 ABC123` 형식을 일관되게 제공합니다.

---

## 향후 개발 계획

### 우선순위 높음

- 이메일 인증코드 5분과 인증 완료 후 가입 가능 30분을 Service에서 완전히 분리합니다.
- 최신 V22 기준의 fresh MySQL migration 통합 테스트를 갱신합니다.
- 이미지 검색 단계적 완화를 실제 Kakao·CDN 환경에서 검증합니다.
- 회원가입, 제품 상태 전이, 이미지 선택과 empty state의 Frontend 자동 테스트를 구성합니다.
- 운영 배포 전 credential 회전 상태와 Git history 공개 정책을 정리합니다.

### 우선순위 중간

- 제품 목록 API를 pagination과 화면용 projection 중심으로 개선합니다.
- 통계와 상태 로그의 반복 query를 집계 query로 최적화합니다.
- 공통 Clock과 UTC·Asia/Seoul 시간 정책을 전체 도메인에 적용합니다.
- 외부 이미지 URL의 지속성을 위해 object storage 또는 proxy/cache 방식을 설계합니다.
- scheduler와 외부 API 상태를 위한 운영 metrics를 추가합니다.

### 장기 개선

- 신뢰 출처와 브랜드 공식 도메인을 운영 데이터로 관리합니다.
- 동일 이미지 검색 결과에 짧은 cache를 적용합니다.
- 사용자 피드백을 바탕으로 우선 사용 추천과 챗봇 등록 흐름을 확장합니다.

---

## 보안 안내

- `backend/config/application-secret.yml`, `.env*`, private key와 인증서는 Git에 포함하지 않습니다.
- 실제 비밀값 대신 `application-secret.yml.example`과 `.env.example`을 사용합니다.
- Kakao Client Secret, JWT Secret, DB 비밀번호와 Resend API Key는 Backend 환경에만 저장합니다.
- 외부 이미지 주소는 SSRF와 Content-Type 검증을 통과한 경우에만 등록합니다.
