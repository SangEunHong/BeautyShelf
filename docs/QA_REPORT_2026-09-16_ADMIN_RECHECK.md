# BeautyShelf 2차 QA 보고서

## 1. 수정 이슈 회귀 결과

| 이슈 | 결과 | 확인 내용 |
| --- | --- | --- |
| P1-01 회원가입 인증 | PASS | 가입 완료 후 `isSignupValid()`/`signupValidUntil` 기준 사용 확인. 인증번호 만료 후 허용시간 내, 허용시간 만료 및 정확한 경계 테스트 PASS. |
| P1-02 관리자 알림 타입 | PASS | `OPEN_AFTER_EXPIRY_DECISION` 한국어 라벨(`개봉 후 사용기한 알림`)과 필터 옵션을 실제 브라우저에서 선택하고 URL 필터 적용 확인. raw enum 미노출. |
| P1-03 관리자 AuditLog | PASS (변경 미수행) | 회원 상태 변경 및 카테고리 생성/수정(명칭·노출·순서)/삭제 경로의 transaction 후 기록 연결을 코드로 확인. 실제 데이터 보호를 위해 변경 요청은 실행하지 않음. 조회 화면에서 임의 기록은 생성되지 않음. |
| P2-01 timezone | PASS | 관리자 알림 요약이 공통 `Clock` Bean을 주입하고 `LocalDate.now(clock)`를 사용하는 것 확인. Backend 전체 테스트 PASS. |
| P2-02 DeliveryLog | PASS | 외부 채널 추가 없음. `IN_APP`은 Notification 저장 성공을 SUCCESS로 기록하고 `scheduledAt`/`sentAt`은 동일 Clock timestamp를 사용. Backend 전체 테스트 PASS. |

## 2. 관리자 기능 결과

| 페이지 | 결과 | 실제 브라우저 검증 내용 | 발견 문제 |
| --- | --- | --- | --- |
| 관리자 Dashboard | PASS | KPI, 회원/제품/카테고리 통계, 최근 회원, 월별 가입 추이 로드 확인. | 없음 |
| 회원 관리 | PASS | 실제 36명 목록, 검색으로 1명 필터, pagination 1/2→2/2 확인. | 상태 변경은 데이터 보호를 위해 미수행 |
| 회원 상세 | PASS | 회원 목록에서 실제 회원 상세로 이동해 기본 정보, 연결 상태, 제품 현황, 약관/계정 상태 표시 확인. | 상태 변경은 미수행 |
| 제품 현황 | PASS | 실제 제품 목록, 만료/30일 요약, 검색으로 1건 필터, 제품 상세 split Drawer와 관리자 조회 전용 문구 확인. | 없음 |
| 카테고리 관리 | PASS | 대분류/소분류 계층, 노출 상태, 연결 제품 수, 순서/관리 컨트롤 표시 확인. | 변경 작업은 안전한 테스트 데이터 부재로 미수행 |
| 알림 현황 | PASS (데이터 제한) | KPI 0건 empty state, 상태 필터, 날짜 범위, `개봉 후 사용기한 알림` 타입 메뉴 및 URL 필터 적용 확인. | 현재 DeliveryLog 실데이터 0건이라 행별 상태·실패 사유·pagination은 미검증 |
| 관리자 활동 로그 | BLOCKED | 페이지, 영역별 summary 0건, 검색/작업 유형/date UI, empty state 로드 확인. | 실제 로그 행과 상세 Drawer가 0건이라 행 선택·상세 내용은 검증 불가 |

관리자 화면 전체에서 확인한 콘솔 error는 없었습니다. React Router future flag warning만 기존 경고로 확인되었습니다. 화면상 4xx/5xx 오류나 반복 호출은 관찰되지 않았습니다.

## 3. 반응형 결과

관리자 Dashboard, 회원, 제품, 카테고리, 알림, 활동 로그를 1440px·768px·390px에서 순차 확인했습니다.

- 세 viewport 모두 `document.documentElement.scrollWidth === clientWidth`: 페이지 전체 horizontal overflow 없음.
- 390px 활동 로그 작업 유형 dropdown은 trigger 바로 아래에 위치함(메뉴 top 약 359.9px, trigger bottom 약 352.6px).
- 390px 제품 상세 Drawer는 약 281px 폭으로 열리고 목록 일부가 유지되며 페이지 overflow 없음.
- toolbar/filter 겹침, X 버튼 누락, 텍스트가 한 글자씩 세로로 깨지는 현상은 관찰되지 않음.
- 실제 활동 로그 행이 없어 활동 로그 Drawer의 모바일 폭은 확인 불가.

## 4. 자동 테스트 결과

| 항목 | 결과 |
| --- | --- |
| Backend `gradlew.bat test` | PASS |
| Frontend TypeScript (`npx tsc -b --pretty false`) | PASS |
| Frontend lint | PASS (기존 `NotificationContext.tsx:97` Fast Refresh warning 1건) |
| Frontend build | PASS (`VITE_API_BASE_URL` 설정) |
| `git diff --check` | PASS (기존 CRLF 변환 경고만 출력) |

## 5. 발견 이슈

신규 FAIL 이슈는 발견되지 않았습니다. 다음은 데이터/권한 환경으로 인한 검증 BLOCKED 항목이며 제품 결함으로 분류하지 않았습니다.

| ID | 우선순위 | 영역 | 문제 | 재현/근거 | 관련 파일 | 수정 권장 |
| --- | --- | --- | --- | --- | --- | --- |
| B-01 | P2 | 관리자 활동 로그 | 현재 DB의 AdminAuditLog가 0건이라 실제 행 선택 및 상세 Drawer를 검증할 수 없음 | `/admin/activity-logs`에서 총 0건 empty state 확인 | `frontend/src/pages/AdminActivityLogsPage.tsx` | 관리자 변경 이력이 존재하는 별도 QA 데이터/환경에서 재검증 |
| B-02 | P2 | 관리자 알림 | 현재 NotificationDeliveryLog가 0건이라 성공/실패/예정 행과 실패 사유를 검증할 수 없음 | `/admin/notifications`에서 전체 발송 건수 0, empty state 확인 | `frontend/src/pages/AdminNotificationsPage.tsx` | 비파괴적인 스테이징 데이터로 행 상태를 재검증 |

## 6. 최종 판단

**경미한 수정 후 배포 가능**

자동 검증과 실제 ADMIN 조회·필터·pagination·Drawer·반응형 확인은 통과했습니다. 다만 실제 AuditLog/DeliveryLog 행이 없는 상태여서 활동 로그 상세와 알림 발송 상태 UI는 별도 스테이징 데이터로 한 번 더 확인해야 합니다.
