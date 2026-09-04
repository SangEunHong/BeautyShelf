# BeautyShelf Figma 리디자인 마이그레이션 맵

> 목적: 기존 React + TypeScript 기능과 타입 구조를 유지한 채 Figma Make 디자인으로 UI만 교체하기 위한 최소 기준입니다. Figma 산출물은 디자인 참고 구현체이며, HTML/TSX 내부의 mock data·임시 state·onclick·임시 navigation은 BeautyShelf 기능으로 간주하지 않습니다.

## 1. 기존 React + TypeScript 화면과 기능 보존 기준

라우팅 기준 파일: `frontend/src/App.tsx`. 실제 API 타입과 호출은 `frontend/src/api/`에 있으며, UI 교체 시 해당 모듈과 반환 타입을 유지합니다.

| 페이지명 | Route | 주요 TSX 파일 | 화면 역할 | UI 교체 후 반드시 유지할 기능 |
|---|---|---|---|---|
| 랜딩/서비스 소개 | `/`, `/service-intro` | `pages/LandingPage.tsx` | 공개 서비스 소개와 시작 진입점 | 인증 여부에 따른 CTA, 로그인/대시보드 이동, `/service-intro` anchor scroll |
| 로그인 | `/login` | `pages/LoginPage.tsx` | 일반·Kakao 로그인 | `login(LoginRequest)`, `getKakaoLoginUrl()`, 저장된 notice/redirect state, 약관 필요 여부에 따른 `/terms-consent` 이동 |
| 회원가입 | `/signup` | `pages/SignupPage.tsx` | 이메일 인증 후 가입 | 이메일 인증 발송/검증, 남은 시간 표시, `SignupRequest` validation, 약관 값, `signup()` 및 Kakao 진입 |
| 아이디 찾기 | `/find-id` | `pages/FindIdPage.tsx` | 계정 식별자 찾기 | `findId()` form/API 연결과 결과/오류 상태 |
| 비밀번호 찾기 | `/find-password` | `pages/FindPasswordPage.tsx` | 인증 코드 기반 비밀번호 변경 | 발송·검증·변경 단계, 타이머, API 오류 분기, 완료 후 logout/로그인 이동 |
| 비밀번호 재설정 | `/reset-password` | `pages/ResetPasswordPage.tsx` | 전달 파라미터 기반 재설정 | query parameter, 새 비밀번호 validation, `confirmPasswordReset()` |
| Kakao callback | `/auth/kakao/callback` | `pages/KakaoCallbackPage.tsx` | OAuth callback 처리 | `code` query parameter, `kakaoCallback(code)`, 토큰/사용자 저장, termsRequired route 분기 |
| 약관 동의 | `/terms-consent` | `pages/TermsConsentPage.tsx` | 로그인 후 약관 저장 | location의 원래 pathname/search 복귀, `agreeTerms(TermsAgreementRequest)`, 저장 사용자 갱신 |
| 대시보드 | `/dashboard` | `pages/DashboardPage.tsx` | KPI·기한 분포·우선 사용·최근 제품 | `getDashboard()`와 `Dashboard` 응답, 제품 등록/상세 이동, D-day·기한 기준·상태 표현, loading/error/empty |
| 제품 목록 | `/products` | `pages/ProductListPage.tsx`, `components/product/ProductCard.tsx` | 보유 제품 탐색 | `getProducts()` 및 완료/폐기 이력 조회, `tab` query parameter filter, 목록 card props, 다시 등록 시 `/products/:id#same-product-add` 이동 |
| 제품 등록 | `/products/new` | `pages/ProductCreatePage.tsx`, `DirectImageUrlInput.tsx`, `ImageCandidateCard.tsx` | 제품과 초기 보유분 생성 | `getCategories()`, `ProductCreateRequest`·`ProductUnitRequest` 조립/validation, 수량/개봉 상태 그룹, `getImageCandidates()`·직접 URL 검증/선택, `createProduct()` 후 생성 id route 이동 |
| 제품 상세 | `/products/:productId` | `pages/ProductDetailPage.tsx`, `ProductUnitCard.tsx` | 제품 공통 정보와 개별 보유분 관리 | route `productId`, `getProduct()`/`getCategories()`, Product·ProductUnit 수정/삭제, 보유분 추가, 현재 표시 보유분, 이미지 modal, `unit` query parameter 및 `#same-product-add` anchor |
| 알림 | `/notifications` | `pages/NotificationsPage.tsx`, `NotificationCard.tsx` | 기한 알림 읽기·결정 | `NotificationContext`의 조회/읽음/모두 읽음, read filter·날짜 group, 제품 route, `UsageDeadlinePolicy` 선택 |
| 통계 | `/statistics` | `pages/StatisticsPage.tsx` | 요약·보유 비율·사용 결과 | 통계 API 6종 호출, 결과 없는 상태, 완료/폐기 KPI에서 제품 목록 query route 이동 |
| 챗봇 연결 | `/chatbot` | `pages/ChatbotPage.tsx` | 카카오 챗봇 연결 코드 관리 | 사용자/채널 URL 조회, 코드 발급·복사·만료 countdown·polling, sessionStorage의 pending code, 연결 해제 confirmation |
| 카테고리 | `/categories` | `pages/CategoriesPage.tsx` | 사용자용 카테고리 조회 | `getCategories()`와 loading/error/empty 처리 |
| 마이페이지 | `/mypage` | `pages/MyPage.tsx` | 계정·알림 설정·탈퇴 | profile/notification setting API, nickname/password validation, saved user 동기화, logout, Kakao 상태, 탈퇴 confirmation |
| 관리자 대시보드 | `/admin` | `pages/AdminDashboardPage.tsx` | 운영 지표와 최근 회원 | `getAdminDashboard()`의 `AdminDashboard`, 최근 회원 상세 route |
| 관리자 회원 목록 | `/admin/users` | `pages/AdminUsersPage.tsx` | 검색·필터·페이지네이션 | `getAdminUsers(AdminUserListParams)`, `query/loginType/status/page/size` query parameter, 상세 route, desktop/mobile 목록 모두 |
| 관리자 회원 상세 | `/admin/users/:userId` | `pages/AdminUserDetailPage.tsx` | 회원 상태 확인·변경 | route `userId`, `getAdminUser()`, 정지 사유 validation, `updateAdminUserStatus()` confirmation modal |
| 관리자 카테고리 | `/admin/categories` | `pages/AdminCategoriesPage.tsx` | 카테고리 관리 | 조회·생성·수정·삭제·정렬 API, parent/보호 카테고리 제약, modal form validation |

### 보존해야 할 핵심 타입 연결

- 인증: `AuthUser`, `LoginRequest`, `LoginResponse`, `SignupRequest`, `TermsAgreementRequest` — `frontend/src/api/authApi.ts`.
- 제품: `ProductSummary`, `ProductDetail`, `ProductUnit`, `ProductCreateRequest`, `ProductUpdateRequest`, `ProductUnitRequest`, `ProductUnitUpdateRequest`, `UsageStatus`, `DateStatus`, `EffectiveDeadlineBasis` — `frontend/src/api/productApi.ts`.
- 제품 후보 이미지: 기존 `productImageApi.ts`의 candidate/직접 URL 검증 응답과 `ImageCandidateCard`·`DirectImageUrlInput` props를 유지합니다.
- 관리자: `AdminDashboard`, `AdminUserSummary`, `AdminUserDetail`, `AdminUsersPage`, `AdminCategory`, `AdminUserListParams` — `frontend/src/api/adminApi.ts`.
- 공통: route 보호는 `auth/ProtectedRoute.tsx`, `auth/AdminRoute.tsx`; 로그인 사용자/토큰은 `auth/authStore.ts`; 전역 알림은 `notifications/NotificationContext.tsx`를 유지합니다.

## 2. Figma Make 화면 확인

Figma 참고 자료 경로는 `design-reference/`입니다. 실제 화면을 표현하는 파일은 아래 두 개이며, package 구성은 별도 React 19/Tailwind 참고 프로젝트입니다(`design-reference/package.json`). 현재 BeautyShelf React 18/Vite/CSS 프로젝트에 그대로 병합하거나 패키지를 교체하지 않습니다.

| Figma 파일 | 표현하는 화면 | 기존 React + TypeScript 대응 |
|---|---|---|
| `design-reference/src/App.tsx` | 랜딩, 통합 로그인/회원가입, 서비스 소개, 사용자 sidebar/topbar, 대시보드, 제품 목록, 제품 상세, 제품 등록, 알림, 통계, 챗봇, 마이페이지 | `LandingPage`, `LoginPage`, `SignupPage`, `AppLayout` 및 대부분 사용자 서비스 화면에 일부 또는 1:1 대응 |
| `design-reference/src/AdminApp.tsx` | 관리자 sidebar/topbar, 관리자 대시보드, 회원 목록, 카테고리 관리 | `AdminLayout`, `AdminDashboardPage`, `AdminUsersPage`, `AdminCategoriesPage`에 일부 또는 1:1 대응 |
| `design-reference/src/index.css` | Figma 참고 앱의 base CSS | 기존 `styles/base.css`, `styles/app.css`의 대체 대상이 아닌 시각 참고 |
| `design-reference/src/main.tsx` | Figma 참고 앱 entry | 기존 `frontend/src/main.tsx`에 대응하지 않음; 실제 app entry를 교체하지 않음 |

Figma `App.tsx`의 `Product`, `Stock`, `Status`와 화면 전환 state는 샘플 모델입니다. 실제 BeautyShelf의 `ProductDetail`, `ProductUnit`, `UsageStatus` 및 React Router를 대체하지 않습니다. Figma `AdminApp.tsx`의 회원·카테고리 목록도 mock data와 local state입니다.

## 3. React + TypeScript ↔ Figma 화면 매핑

| 기존 화면 | Route | 주요 TSX 파일 | Figma 화면 | 매핑 상태 |
|---|---|---|---|---|
| 랜딩/서비스 소개 | `/`, `/service-intro` | `LandingPage.tsx` | `App.tsx`의 `LandingPage`, `IntroPage` | 일부 대응 |
| 로그인 | `/login` | `LoginPage.tsx` | `App.tsx`의 `AuthPage(login)` | 일부 대응 |
| 회원가입 | `/signup` | `SignupPage.tsx` | `App.tsx`의 `AuthPage(signup)` | 일부 대응 |
| 아이디 찾기 | `/find-id` | `FindIdPage.tsx` | 없음 | Figma 대응 화면 없음 |
| 비밀번호 찾기 | `/find-password` | `FindPasswordPage.tsx` | 없음 | Figma 대응 화면 없음 |
| 비밀번호 재설정 | `/reset-password` | `ResetPasswordPage.tsx` | 없음 | Figma 대응 화면 없음 |
| Kakao callback | `/auth/kakao/callback` | `KakaoCallbackPage.tsx` | 없음 | Figma 대응 화면 없음 |
| 약관 동의 | `/terms-consent` | `TermsConsentPage.tsx` | `AuthPage(signup)`의 약관 UI | 일부 대응 |
| 대시보드 | `/dashboard` | `DashboardPage.tsx` | `App.tsx`의 `Dashboard` | 1:1 대응 |
| 제품 목록 | `/products` | `ProductListPage.tsx` | `App.tsx`의 `ProductList` | 일부 대응 |
| 제품 등록 | `/products/new` | `ProductCreatePage.tsx` | `App.tsx`의 `Register` | 일부 대응 |
| 제품 상세 | `/products/:productId` | `ProductDetailPage.tsx` | `App.tsx`의 `ProductDetail` | 일부 대응 |
| 알림 | `/notifications` | `NotificationsPage.tsx` | `App.tsx`의 `Notifications` | 일부 대응 |
| 통계 | `/statistics` | `StatisticsPage.tsx` | `App.tsx`의 `Stats` | 일부 대응 |
| 챗봇 연결 | `/chatbot` | `ChatbotPage.tsx` | `App.tsx`의 `Chatbot` | 일부 대응 |
| 카테고리 | `/categories` | `CategoriesPage.tsx` | 없음 | Figma 대응 화면 없음 |
| 마이페이지 | `/mypage` | `MyPage.tsx` | `App.tsx`의 `MyPage` | 일부 대응 |
| 관리자 대시보드 | `/admin` | `AdminDashboardPage.tsx` | `AdminApp.tsx`의 `AdminDashboard` | 1:1 대응 |
| 관리자 회원 목록 | `/admin/users` | `AdminUsersPage.tsx` | `AdminApp.tsx`의 `AdminMembers` | 일부 대응 |
| 관리자 회원 상세 | `/admin/users/:userId` | `AdminUserDetailPage.tsx` | 없음 | Figma 대응 화면 없음 |
| 관리자 카테고리 | `/admin/categories` | `AdminCategoriesPage.tsx` | `AdminApp.tsx`의 `AdminCategories` | 일부 대응 |
| Figma-only app shell state | 해당 없음 | 해당 없음 | `App.tsx`의 view/page state, `AdminApp.tsx`의 page state | 기존 프론트 대응 화면 없음 |

## 4. 화면별 기능 보존 항목

### 인증 및 공개 화면

#### 반드시 유지

- React Router의 개별 route와 `ProtectedRoute`/`AdminRoute` 보호 규칙.
- 일반 로그인·Kakao OAuth·callback, 토큰/사용자 저장, termsRequired 분기.
- 회원가입 이메일 인증 흐름과 타이머, 비밀번호 찾기/재설정의 단계별 validation·API 오류 처리.
- 약관 동의 완료 후 원래 pathname/search로 돌아가는 location state 처리.

#### Figma 기준으로 교체 가능

- landing, login/signup form의 layout, JSX 구조, typography, color, button·input의 시각 스타일.

#### Figma에서 그대로 가져오면 안 되는 것

- `AuthPage`의 단일 mock login/signup 전환 state, 샘플 email/password state, 임시 `onEnter` callback.
- Figma에 없는 account recovery와 Kakao callback을 제거하는 구현.

### 사용자 공통 shell·대시보드

#### 반드시 유지

- `AppLayout`의 `Outlet`, `NotificationProvider`, responsive sidebar drawer와 topbar 알림/제품 추가 action.
- 실제 메뉴 route, logout, 저장 사용자 정보, unread 알림 action.
- `getDashboard()`의 응답과 KPI·기한 기준/D-day·상태 표시, loading/error/empty 상태.

#### Figma 기준으로 교체 가능

- sidebar/topbar/footer의 구조와 메뉴의 시각 표현, dashboard card/차트/목록 layout.

#### Figma에서 그대로 가져오면 안 되는 것

- Figma `AppShell`의 string page state와 샘플 제품 수치, 클릭으로 state만 바꾸는 navigation.

### 제품 목록·등록·상세

#### 반드시 유지

- `ProductSummary`/`ProductDetail`/`ProductUnit` 데이터 모델과 `UsageStatus`, 기한 기준/D-day 계산 결과.
- 제품 목록의 API 병렬 조회, filter와 `tab` query parameter, 다시 등록 anchor 이동.
- 등록 form의 category 조회, 입력 validation, 보유분 수량/개봉 상태 변환, 이미지 후보 검색·직접 URL 검증, `ProductCreateRequest` 생성과 등록 후 상세 route.
- 상세 route `productId`, unit query/anchor, 제품·보유분 CRUD, 보유분 상태 전이·현재 표시 선택, 이미지 선택 modal의 save/cancel/error state.
- `ProductCard`, `ProductUnitCard`, `ImageCandidateCard`, `DirectImageUrlInput`이 받는 실제 props와 API 타입.

#### Figma 기준으로 교체 가능

- 제품 grid/card, 상세 hero, 보유분 card, 등록 wizard/form의 레이아웃과 시각 디자인.

#### Figma에서 그대로 가져오면 안 되는 것

- Figma의 `Product`/`Stock` mock type, 샘플 제품·이미지·날짜, local edit/expiry toggle state를 실제 저장으로 오인하는 구현.
- Figma 등록 wizard가 생략한 API 요청, 카테고리 id, 이미지 검증, 복수 보유분/별도 재구매/삭제 action을 제거하는 구현.

### 알림·통계·챗봇·마이페이지

#### 반드시 유지

- 알림 context의 fetch/read/read-all, 날짜 group/filter, 제품 link, 개봉 후 기한 `UsageDeadlinePolicy` 결정.
- 통계 API 응답과 데이터 없음 분기, KPI 클릭의 products query navigation.
- 챗봇 연결 코드 발급/복사/만료/polling/sessionStorage/해제와 실제 channel URL.
- 마이페이지의 profile·password·notification setting·withdrawal API, validation, saved user 갱신과 logout.

#### Figma 기준으로 교체 가능

- 알림 list, 차트, chatbot card, account panel, toggle/modal의 layout·CSS·문구 배치.

#### Figma에서 그대로 가져오면 안 되는 것

- Figma 알림의 local `readIds`/기한 state, 통계의 하드코딩 수치, 챗봇 `connected` toggle, 마이페이지 샘플 사용자/저장·탈퇴 함수.

### 관리자 화면

#### 반드시 유지

- `AdminRoute` 권한 확인, 별도 `AdminLayout` route shell.
- 관리자 dashboard·회원 목록/상세·카테고리 API, 회원 목록 query parameter/pagination, 회원 정지 사유 validation.
- category 생성/수정/삭제/정렬과 parent/보호 category 제약.

#### Figma 기준으로 교체 가능

- 관리자 sidebar/topbar, dark/light visual treatment, dashboard/목록/card/table layout.

#### Figma에서 그대로 가져오면 안 되는 것

- `AdminApp.tsx`의 mock members/categories, local 검색/선택 state, API 없는 category add state.

## 5. 기능 손실 위험 확인

| 위험 영역 | 실제 결합 지점 | UI 교체 시 주의 |
|---|---|---|
| 제품 등록 | `ProductCreatePage.tsx` | 화면 state가 `ProductCreateRequest`와 unit 배열, category/image API, validation, 등록 후 route로 직접 연결됨 |
| 제품 상세/보유분 | `ProductDetailPage.tsx`, `ProductUnitCard.tsx` | `productId`, `unit` query, anchor, CRUD와 상태 전이·현재 보유분 선택·이미지 modal이 한 화면에 결합됨 |
| 인증 | `LoginPage.tsx`, `SignupPage.tsx`, `FindPasswordPage.tsx`, `KakaoCallbackPage.tsx`, `authStore.ts` | API 결과의 token/user 저장과 route 분기, 이메일 인증 timer, OAuth query parameter가 시각 UI와 함께 존재함 |
| 알림 | `NotificationContext.tsx`, `NotificationsPage.tsx`, `Topbar.tsx` | 동일 notification state가 목록과 topbar popover에 공유되며 읽음/기한 결정이 API와 연결됨 |
| 챗봇 | `ChatbotPage.tsx` | connection code 수명, sessionStorage, polling, clipboard fallback, actual channel URL이 UI action에 결합됨 |
| 관리자 회원 | `AdminUsersPage.tsx`, `AdminUserDetailPage.tsx` | URL search parameter가 API pagination/filter와 연결되고, `userId` route와 정지 사유 validation이 존재함 |
| 관리자 카테고리 | `AdminCategoriesPage.tsx` | modal UI가 CRUD/reorder API와 parent·보호 category 제약을 직접 호출함 |

## 적용 경계

- 실제 적용은 Figma HTML을 복사하는 방식이 아니라, 현재 `frontend/src/`의 React 18 + TypeScript + React Router + API 모듈 위에 **새 TSX와 CSS**를 구현하는 방식이어야 합니다.
- `design-reference/package.json`의 React 19/Tailwind 의존성은 참고 프로젝트 전용입니다. 기존 `frontend/package.json`을 교체하거나 의존성을 추가하는 근거가 아닙니다.
- API path, 인증 저장, route path/parameter, response/request type, loading/error/empty/disabled state는 디자인 교체 범위 밖의 기능 계약으로 유지합니다.
