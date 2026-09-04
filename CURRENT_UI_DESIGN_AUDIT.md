# BeautyShelf 현재 UI 디자인 현황

> 목적: Figma Make 또는 후속 UI 작업이 현재 서비스의 기능, 화면 구성, 정보 우선순위를 이해하도록 돕는 현황 문서입니다. 코드에 구현된 구조와 스타일만 기록하며, 개선안이나 신규 기능 제안은 포함하지 않습니다.

## 1. 프론트엔드 기본 구조

### 기술과 구성

- **React 18.3 + TypeScript 5.6 + Vite 5.4** SPA입니다. 라우팅은 `react-router-dom` 6, HTTP 통신은 Axios를 사용합니다. 경로: `frontend/package.json`, `frontend/src/App.tsx`.
- 인증 상태는 `frontend/src/auth/`, API 모듈은 `frontend/src/api/`, 페이지는 `frontend/src/pages/`, 공유 UI는 `frontend/src/components/`에 분리되어 있습니다.
- 스타일은 CSS 파일 기반입니다. 전역 토큰·reset은 `frontend/src/styles/base.css`, 서비스/페이지/반응형 규칙은 `frontend/src/styles/app.css`, 진입점은 `frontend/src/styles/index.css`입니다. 페이지와 컴포넌트는 주로 className으로 이 CSS를 사용합니다.
- 별도 UI 라이브러리나 아이콘 패키지는 `package.json`에 없습니다. 메뉴, 알림, 비밀번호 보기 등은 인라인 SVG와 CSS 도형을 사용합니다. 관련 경로: `frontend/src/components/layout/Sidebar.tsx`, `Topbar.tsx`, `components/auth/PasswordVisibilityIcon.tsx`.
- CSS 변수 기반의 전역 theme가 있습니다. `:root`에 색상, radius, shadow, 사용자 페이지 제목 크기를 선언합니다. 경로: `frontend/src/styles/base.css`, `frontend/src/styles/app.css`.

### 주요 디렉터리

```text
frontend/src/
├─ api/            # 인증, 제품, 이미지, 대시보드, 알림, 통계 등 API 계약
├─ auth/           # 토큰/사용자 저장소와 ProtectedRoute, AdminRoute
├─ components/
│  ├─ layout/      # 사용자 공통 shell, sidebar, topbar, footer
│  ├─ admin/       # 관리자 shell, sidebar, topbar
│  ├─ product/     # 제품/보유분/이미지 UI
│  ├─ dashboard/   # KPI card
│  ├─ notification/# 알림 card
│  ├─ auth/        # 인증 화면 layout과 password icon
│  └─ ui/          # Button, Card, Badge, EmptyState 등
├─ notifications/  # 전역 알림 상태
├─ pages/          # route 단위 화면
├─ styles/         # 전역 CSS와 반응형 규칙
└─ App.tsx         # 전체 route 선언
```

## 2. 현재 페이지 및 Route

### 공개·인증 화면

| 페이지 | Route | 관련 파일 | 목적·주요 section 및 행동 | 현재 디자인 특징 |
|---|---|---|---|---|
| 랜딩/서비스 소개 | `/`, `/service-intro` | `pages/LandingPage.tsx` | 서비스 소개, 제품 관리 흐름, 기능 요약, 로그인·시작 CTA | 큰 hero 타이포그래피, 둥근 floating navigation, 제품/차트 모형과 큰 카드 섹션 |
| 로그인 | `/login` | `pages/LoginPage.tsx`, `components/auth/AuthLayout.tsx` | 이메일/비밀번호 로그인, Kakao 로그인, 회원가입·계정 복구 이동 | 공통 인증 shell의 중앙 form과 보조 소개 영역 |
| 회원가입 | `/signup` | `pages/SignupPage.tsx` | 이메일 인증, 기본 정보·비밀번호 입력, 약관 동의, Kakao 로그인 | 단계성 form, 인증 타이머/상태 메시지, 둥근 입력·버튼 |
| 아이디 찾기 | `/find-id` | `pages/FindIdPage.tsx` | 계정 식별 정보 입력과 아이디 찾기 | 인증 공통 form layout |
| 비밀번호 찾기 | `/find-password` | `pages/FindPasswordPage.tsx` | 인증 코드 발송·검증 후 비밀번호 변경 흐름 | 인증 공통 form, 타이머와 password visibility button |
| 비밀번호 재설정 | `/reset-password` | `pages/ResetPasswordPage.tsx` | 전달된 재설정 정보로 새 비밀번호 입력 | 인증 공통 form |
| Kakao callback | `/auth/kakao/callback` | `pages/KakaoCallbackPage.tsx` | Kakao 로그인 callback 처리 및 결과 안내 | 별도 callback 상태 화면 |
| 약관 동의 | `/terms-consent` | `pages/TermsConsentPage.tsx` | 로그인 후 필수/선택 약관 동의 저장 | 인증 form 안의 agreement section |

### 사용자 서비스 화면

| 페이지 | Route | 관련 파일 | 목적·주요 section 및 행동 | 현재 디자인 특징 |
|---|---|---|---|---|
| 대시보드 | `/dashboard` | `pages/DashboardPage.tsx` | 전체/사용중/미개봉/임박/만료 KPI, 기한 구간 분포, 먼저 사용할 제품, 최근 제품 확인; 제품 등록·상세 이동 | 상단 PageTitle, 5개 metric card, chart-like horizontal bars와 제품 행 card |
| 내 화장품 | `/products` | `pages/ProductListPage.tsx`, `components/product/ProductCard.tsx` | 제품 목록 탐색, 상태·카테고리 등의 filter/sort, 상세 이동, 다시 등록 | 선반형 제품 grid, 제품 이미지 중심 card, D-day와 상태 badge |
| 제품 등록 | `/products/new` | `pages/ProductCreatePage.tsx`, `components/product/DirectImageUrlInput.tsx`, `ImageCandidateCard.tsx` | 공통 제품 정보·선택 정보·보유분·대표 이미지 후보 입력, 직접 이미지 URL 검증, 등록 | 여러 form card로 나뉜 긴 단일 입력 화면 |
| 제품 상세 | `/products/:productId` | `pages/ProductDetailPage.tsx`, `ProductUnitCard.tsx`, `ProductImage.tsx` | 공통 제품 정보 편집/삭제, 대표 이미지 변경, 같은 제품 보유분 추가, 보유분 수정·삭제·상태 변경·상단 표시 선택 | 상단 제품 hero와 정보 card, 보유분별 card 목록, 이미지 선택 modal |
| 알림 | `/notifications` | `pages/NotificationsPage.tsx`, `components/notification/NotificationCard.tsx` | 읽음/안 읽음 filter, 모두 읽음, 제품 이동, 개봉 후 기한 결정 | 날짜 group과 기한 accent가 있는 compact notification card |
| 통계 | `/statistics` | `pages/StatisticsPage.tsx` | 요약 KPI, 사용율/보유 비율, 제품·월별·카테고리별 사용 결과 열람, 제품 등록 이동 | dashboard와 유사한 metric card, 그래프/결과 panel, empty state |
| 챗봇 연결 | `/chatbot` | `pages/ChatbotPage.tsx` | 연결 코드 발급·복사·카카오 채널 열기·연결 해제, 챗봇 명령 확인 | 연결 상태 badge, 코드 box, 안내/명령 card, 해제 confirmation modal |
| 카테고리 | `/categories` | `pages/CategoriesPage.tsx` | 현재 사용 가능한 제품 카테고리 확인 | 사용자 페이지 title과 카테고리 목록 UI |
| 마이페이지 | `/mypage` | `pages/MyPage.tsx` | 프로필/닉네임, 비밀번호, 알림 설정, Kakao 연결 상태, 회원 탈퇴 관리 | 2열 중심의 account card와 form, 탈퇴 confirmation modal |

### 관리자 화면

| 페이지 | Route | 관련 파일 | 목적·주요 section 및 행동 | 현재 디자인 특징 |
|---|---|---|---|---|
| 관리자 대시보드 | `/admin` | `pages/AdminDashboardPage.tsx` | 서비스·회원·제품 관련 관리자 지표 확인 | 별도 관리자 shell 안의 KPI/요약 panel |
| 회원 관리 | `/admin/users` | `pages/AdminUsersPage.tsx` | 회원 목록, 검색/필터, 회원 상세 이동 | 관리용 목록/테이블 성격의 화면 |
| 회원 상세 | `/admin/users/:userId` | `pages/AdminUserDetailPage.tsx` | 개별 회원 정보와 상태 확인·관리 | 관리자 상세 card/form |
| 카테고리 관리 | `/admin/categories` | `pages/AdminCategoriesPage.tsx` | 카테고리 생성·수정·정렬 등 관리 | 관리자 목록과 관리 form |

Route 보호 구조는 `frontend/src/App.tsx`, `frontend/src/auth/ProtectedRoute.tsx`, `frontend/src/auth/AdminRoute.tsx`에 있습니다. `/terms-consent`와 사용자/관리자 화면은 로그인 보호 대상이며, 관리자 화면은 추가 권한 보호를 받습니다.

## 3. 전체 Layout / Navigation

### 로그인한 사용자 shell

```text
AppLayout
├─ GlobalStatusBar
├─ Sidebar
│  ├─ 브랜드
│  ├─ 사용자 카드 → 마이페이지
│  ├─ Main: 서비스 소개, 대시보드, 내 화장품, 제품 등록, 알림, 통계
│  ├─ Connect: 챗봇 연결
│  └─ 로그아웃
├─ Main
│  ├─ Topbar: sidebar toggle, 알림 popover, 제품 추가
│  └─ Route content
└─ AppFooter: 서비스/연결/계정/정보 링크
```

- 관련 파일: `components/layout/AppLayout.tsx`, `Sidebar.tsx`, `Topbar.tsx`, `GlobalStatusBar.tsx`, `AppFooter.tsx`, `SiteFooter.tsx`.
- Topbar의 알림 button은 unread count와 최근 알림 popover, 모두 읽음, 전체 알림 이동을 제공합니다. 제품 추가 CTA는 `/products/new`로 연결됩니다.
- Desktop에서는 sidebar와 main content가 나란한 application shell입니다. `1024px` 미만에서는 menu button으로 sidebar drawer를 열고 overlay·Escape로 닫습니다. `AppLayout.tsx`와 `AdminLayout.tsx`에서 이 동작을 구현합니다.
- Footer는 상세 링크를 포함하며, desktop/mobile에서 스크롤 위치와 입력에 따라 확장/접힘 동작을 가집니다. 관련 파일: `components/layout/AppFooter.tsx`.

### 관리자 shell

```text
AdminLayout
├─ AdminSidebar: 관리자 메뉴
├─ AdminTopbar: menu toggle
├─ Main: 관리자 route content
└─ AppFooter
```

관련 파일은 `components/admin/AdminLayout.tsx`, `AdminSidebar.tsx`, `AdminTopbar.tsx`입니다. 사용자 shell과 같은 responsive drawer 원칙을 사용하지만 관리자 메뉴는 별도 컴포넌트입니다.

### 비로그인 화면

인증 화면은 `components/auth/AuthLayout.tsx`와 `AuthHero.tsx`를 공유합니다. 랜딩은 공통 로그인 shell이 아닌 `LandingPage.tsx` 자체 navigation과 section 구성으로 렌더링됩니다.

## 4. 핵심 UI Component

| UI | 관련 파일 | 사용 위치·역할 | 현재 디자인 특징 |
|---|---|---|---|
| 사용자 navigation | `components/layout/Sidebar.tsx`, `Topbar.tsx` | 로그인한 전 페이지의 메뉴, 알림, 빠른 제품 추가 | text+선형 SVG icon, 활성 메뉴 상태, 둥근 top bar/button |
| 공통 PageTitle | `components/ui/PageTitle.tsx` | 사용자 서비스 페이지 상단 | eyebrow, 큰 제목, 설명, 선택적 action의 반복 구조 |
| Button | `components/ui/Button.tsx`, `styles/base.css` | form, modal, 주요 CTA | primary/secondary/ghost/danger/kakao variant와 sm/md/lg 크기 |
| Card | `components/ui/Card.tsx` | 마이페이지 등 panel | default/soft/outlined variant; 페이지별 class가 추가 스타일을 가짐 |
| Badge / D-day | `components/ui/Badge.tsx`, `utils/deadline.ts` | 제품, 보유분, 알림, 대시보드 | 작은 pill; 일반 상태 badge와 D-day tone을 분리 |
| EmptyState / StatusMessage | `components/ui/EmptyState.tsx`, `StatusMessage.tsx` | 데이터 없음, loading/error/success | action 가능 card형 empty state와 메시지 영역 |
| ProductCard | `components/product/ProductCard.tsx` | 제품 목록 | 큰 이미지 영역 위 D-day/이미지 label, 본문 정보와 하단 metric grid |
| ProductUnitCard | `components/product/ProductUnitCard.tsx` | 제품 상세의 보유분 목록 | 보유분 번호, 현재 제품/별도 재구매/D-day/상태 badge, 기한 요약과 inline edit action |
| 이미지 선택 UI | `components/product/ImageCandidateCard.tsx`, `DirectImageUrlInput.tsx` | 제품 등록·상세 modal | 검색 후보 card와 직접 URL preview/검증 control |
| MetricCard | `components/dashboard/MetricCard.tsx` | 대시보드·통계 | label, 큰 숫자, hint로 구성된 pastel tone KPI card |
| NotificationCard | `components/notification/NotificationCard.tsx` | 알림 목록 | D-day block, 썸네일, 제품/메시지/meta, 읽음·결정 action을 한 card에 배치 |
| FilterChips / CustomSelect | `components/ui/FilterChips.tsx`, `CustomSelect.tsx` | 제품 목록·입력 form | pill 형태 filter와 custom select/input 조합 |

## 5. Product UI 상세

### 제품 목록 card

관련 파일: `components/product/ProductCard.tsx`, `pages/ProductListPage.tsx`, `utils/productListView.ts`.

- **가장 강조되는 정보**: 제품 이미지, D-day, 브랜드+제품명입니다. 이미지 위에는 D-day badge와 이미지 관련 label이 놓이고, 제품명은 card body의 heading입니다.
- **보조 정보**: 제품 유형과 카테고리, 색상/호수, 보유분 번호, 상태/재구매 등 badge, view model이 제공하는 metric입니다.
- card 전체는 제품 상세로 이동하는 link이며, 목록의 다시 등록 동작은 별도 button으로 존재할 수 있습니다.

### 제품 상세와 보유분

관련 파일: `pages/ProductDetailPage.tsx`, `components/product/ProductUnitCard.tsx`, `ProductMetaGrid.tsx`.

- 공통 제품 영역은 브랜드, 제품명, 카테고리, 제품 유형, 색상/호수, 개봉 후 사용 개월 수, 이미지와 추가 정보를 표시/편집합니다.
- 제품 단위 보유분에는 보유 제품 번호, 현재 제품 여부, 별도 재구매 여부, 상태, 유통기한, 개봉일, 개봉 후 만료일, 등록일을 표시합니다.
- 활성 보유분(`UNOPENED`, `IN_USE`)은 유통기한과, 존재할 때 개봉 후 사용기한을 별도 요약으로 보여 줍니다.
- 가능한 행동은 제품 정보 수정·삭제, 대표 이미지 검색/직접 URL 선택/저장, 같은 제품 보유분 추가, 보유분 수정·저장·삭제, 상태 변경, 상단에 표시할 보유분 선택입니다.
- `ProductMetaGrid`는 보유 수, 미개봉 수, 가장 가까운 기한/기한 label을 요약합니다.

## 6. 유통기한 상태 UI

관련 파일: `components/ui/Badge.tsx`, `utils/deadline.ts`, `components/product/ProductUnitCard.tsx`, `components/notification/NotificationCard.tsx`, `styles/base.css`.

- D-day는 `DdayBadge`로 표시하고, `getDdayTone` 결과에 따른 class로 색조를 정합니다. 제품 card, 보유분 card, 대시보드, 알림에서 반복됩니다.
- 기한 기준은 `유통기한` 또는 `개봉 후 사용기한`이라는 lavender badge/text로 함께 드러납니다. 보유분 상세에서는 두 날짜를 모두 확인할 수 있습니다.
- 사용 상태는 실제 enum인 `UNOPENED`(미개봉), `IN_USE`(사용 중), `FINISHED`(사용완료), `DISCARDED`(폐기)를 label+badge로 표시합니다. `IN_USE`는 blush, `FINISHED`는 success, `DISCARDED`는 danger, `UNOPENED`는 neutral tone을 사용합니다.
- 대시보드는 임박·만료 수를 warning/danger metric card로, 제품/최근 목록은 D-day와 date status badge로 보여 줍니다.
- 알림 card는 D-day block, 알림 유형(`D-90`, `D-60`, `D-30`, `D-7`, 당일, 만료, 결정 필요), 읽음/안 읽음 text·dot, 유통기한 결정 panel을 함께 사용합니다.

## 7. 현재 디자인 스타일 요약

확인된 대표값은 `frontend/src/styles/base.css` 기준입니다.

| 항목 | 확인된 값 또는 방식 |
|---|---|
| 기본 배경 | `#fbf7f2`; blush/lavender/soft-white를 섞은 linear gradient 배경 |
| 표면 | `#ffffff`, `#fffaf7`; 반투명 white surface도 landing/top navigation에서 사용 |
| 본문·보조 텍스트 | `#241f23`, `#746b72`, `#9d9298` |
| 주요 accent | primary `#8f6fd4`/hover `#7f60c9`; blush `#d98291`; warning `#d89b43`; danger `#cf635c`; success `#6d9a7d` |
| Font | `Inter, Pretendard, Apple SD Gothic Neo, ui-sans-serif, system-ui` 순서의 sans-serif; landing 강조 문구에는 Georgia/Times New Roman italic serif 사용 |
| Radius | `8px`, `12px`, `18px`, `24px` token; button/navigation/badge에는 `999px` pill |
| Shadow | soft `0 12px 28px rgba(78, 58, 88, .08)`, card `0 18px 44px rgba(78, 58, 88, .11)` |
| 기본 button/input | button 최소 높이 `42px`, input 최소 높이 `44px`; input radius `12px` |
| Page title | 사용자 페이지 기본 `48px`, 1024px 이하 `44px`, 640px 이하 `38px` |
| 콘텐츠 폭 예시 | 로그인 사용자 global navigation은 `min(100%, 1020px)`; landing navigation은 `1120px`, 주요 landing 영역은 `1220~1320px` 최대폭 |
| Icon | 외부 icon set 대신 24×24 viewBox의 stroke SVG와 CSS 기반 단순 아이콘 |

## 8. 현재 디자인의 시각적 특징

- warm cream 배경 위에 lavender, blush, sage 계열의 부드러운 pastel accent를 사용합니다.
- 사용자 서비스 화면은 둥근 card와 pill badge가 중심인 SaaS dashboard 성격입니다.
- D-day, 상태, 기한 기준을 badge로 반복 노출해 제품의 시간 상태를 빠르게 구분하도록 구성합니다.
- 제품 card는 이미지가 가장 큰 시각 요소이며, 정보는 제목 → badge → metric 순으로 계층화됩니다.
- 랜딩은 oversized heading, italic serif 강조, phone/차트 모형, 반투명 surface를 사용해 앱 화면보다 더 editorial한 인상을 냅니다.
- 로그인 후 app shell은 sidebar + topbar + content + footer 구조이며, 모바일에서는 overlay drawer로 전환됩니다.
- card, navigation, button은 둥근 radius와 약한 보라색 계열 shadow를 반복합니다.
- empty state와 loading/error 상태가 주요 사용자 페이지에 명시적으로 구현되어 있습니다.
- 사용자 페이지 title 체계는 공통 CSS로 맞추지만, landing과 관리자 화면은 별도의 layout/class를 사용합니다.
- 공통 `Button`, `Badge`, `Card`가 존재하는 한편, 대시보드 panel, notification card, product detail/form 등은 목적별 class로 세부 스타일을 추가합니다.

# Figma Make 전달용 요약

## 서비스

BeautyShelf는 화장품, 샘플, 렌즈·인공눈물 등의 **개별 보유분**을 관리하는 웹 서비스입니다. 제품 공통 정보와 실제 보유분을 분리하며, 유통기한·개봉 후 사용기한·D-day·상태를 중심으로 제품 등록, 알림, 통계, 카카오 연동, 관리자 기능을 제공합니다.

## 주요 화면

- 공개: 랜딩/서비스 소개, 로그인, 회원가입, 아이디·비밀번호 찾기/재설정, Kakao callback.
- 사용자: 대시보드, 내 화장품 목록, 제품 등록, 제품 상세, 알림, 통계, 챗봇 연결, 카테고리, 마이페이지.
- 관리자: 관리자 대시보드, 회원 목록/상세, 카테고리 관리.

## Navigation

로그인 후에는 좌측 sidebar의 **서비스 소개 / 대시보드 / 내 화장품 / 제품 등록 / 알림 / 통계 / 챗봇 연결** 메뉴가 핵심입니다. Topbar에는 mobile menu, unread 알림 popover, `제품 추가` action이 있습니다. 사용자 정보 카드는 마이페이지로 이동하며 logout을 제공합니다. 모바일에서는 sidebar가 drawer가 됩니다.

## 핵심 UI

- **Product**: 이미지, 브랜드·제품명, 제품 유형·카테고리, 색상/호수, 보유분 번호, 상태 badge, D-day, 보유/미개봉/기한 요약.
- **보유분**: 상태, 유통기한, 개봉일, 개봉 후 만료일, 등록일, 현재 제품 여부, 별도 재구매 여부, 수정/삭제/상단 표시 action.
- **유통기한 상태**: D-day pill, 유통기한 또는 개봉 후 사용기한 label, 미개봉/사용 중/사용완료/폐기 badge, 임박·만료 KPI 및 알림 card.
- **Dashboard/통계**: KPI metric card, 기한 분포, 우선 사용 목록, 최근 제품, 사용 결과/empty state.
- **Form/Modal**: 제품 입력 여러 section, 이미지 검색 후보와 직접 URL 검증, 알림 결정 및 챗봇/회원 탈퇴 confirmation modal.

## 현재 디자인 스타일

- **Color**: cream background, white surface, lavender primary, blush/warning/danger/success 상태색.
- **Typography**: Korean system sans 중심; landing 강조만 italic serif 혼용.
- **Layout**: desktop app shell의 sidebar + topbar + content, responsive drawer; 카드 grid와 넓은 여백.
- **Card/Radius**: 12~24px rounded card, pill button/badge, 부드러운 보라색 그림자.
- **Icon**: 외부 라이브러리 없이 simple inline SVG와 CSS icon.

## 새 디자인에서도 반드시 유지해야 하는 기능적 정보

- 제품 이미지, 브랜드/제품명, 카테고리, 제품 유형, 색상·호수.
- 개별 보유분 수와 번호, 미개봉 수, 현재 표시 보유분.
- 유통기한, 개봉일, 개봉 후 만료일, 어떤 기한을 기준으로 하는지, D-day, 임박/만료 여부.
- 사용 상태(미개봉/사용 중/사용완료/폐기), 별도 재구매 표시.
- 제품 등록, 공통 제품 수정/삭제, 보유분 추가·수정·삭제·상태 변경, 대표 이미지 검색/선택/직접 URL 검증.
- dashboard KPI·우선 사용/최근 제품, 알림 읽음·기한 결정·제품 이동, 통계 결과.
- 계정/알림 설정/Kakao 연결, 챗봇 연결 코드, 관리자 회원·카테고리 관리.
