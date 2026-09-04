# BeautyShelf 개발환경 복구 가이드

> 작성 기준일: 2026-07-31 (Asia/Seoul)  
> 목적: Windows 초기화, 메인보드 교체 또는 새 컴퓨터에서 BeautyShelf 개발환경을 동일하게 복구합니다.  
> 보안: 이 문서는 비밀번호, JWT Secret, API Key, 토큰 및 OAuth 인증정보의 실제 값을 포함하지 않습니다.

## 1. 시스템 기본 정보

| 항목 | 현재 환경 |
|---|---|
| 운영체제 | Microsoft Windows 11 Home |
| Windows 버전 | 10.0.26200, Build 26200 |
| 시스템 아키텍처 | AMD64 / x64 |
| Windows 사용자 경로 | `%USERPROFILE%`로 표기하며 실제 사용자명은 문서에서 생략합니다. |
| BeautyShelf 프로젝트 경로 | `C:\projects\BeautyShelf` |
| 작성일 | 2026-07-31 |
| Git 브랜치 | `main` |
| Git 원격 저장소 | `origin` → `https://github.com/SangEunHong/BeautyShelf.git` |
| 최근 커밋 | `9104f10` - 카카오 이미지 검색 품질 개선2 |

새 컴퓨터에서는 프로젝트 위치를 다른 경로로 선택해도 됩니다. 다만 이 문서의 명령은 현재 경로인 `C:\projects\BeautyShelf`를 기준으로 작성했습니다.

## 2. 개발도구 버전

| 항목 | 현재 버전 | 확인 명령 | 새 Windows 설치 참고 |
|---|---|---|---|
| Java JDK | Eclipse Temurin OpenJDK 21.0.11 LTS | `java -version`, `javac -version` | Java 21 JDK를 설치하고 `JAVA_HOME`과 PATH를 설정합니다. |
| Gradle | 8.10.2 | `backend\gradlew.bat --version` | 시스템 Gradle 대신 저장소의 Gradle Wrapper를 사용합니다. |
| Node.js | 24.18.0 | `node -v` | 현재 환경과 같은 Node.js 24 계열을 권장합니다. |
| npm | 11.16.0 | `npm -v` | Node.js 설치에 포함된 npm을 사용합니다. |
| pnpm | 11.9.0 | `pnpm -v` | 설치되어 있지만 BeautyShelf는 npm과 `package-lock.json`을 사용합니다. |
| Yarn | 명령 실행 불가 | `yarn -v` | 프로젝트에서 사용하지 않습니다. |
| MySQL Server/CLI | 8.0.46 | 전체 경로의 `mysql.exe --version` | CLI가 PATH에 없어 전체 경로를 사용하거나 PATH를 추가합니다. |
| Git | 2.55.0.windows.1 | `git --version` | Git for Windows를 설치합니다. |
| VS Code | 1.131.0 x64 | `code --version` | `code` 명령을 PATH에 등록합니다. |
| Codex Desktop | 26.721.11231.0 | Windows 앱 패키지 정보 | `codex --version`은 현재 접근 오류가 있어 Desktop 앱 버전을 기록했습니다. |

### Gradle Wrapper 정보

- Wrapper 위치: `C:\projects\BeautyShelf\backend\gradlew.bat`
- Gradle: 8.10.2
- Launcher JVM: Eclipse Adoptium 21.0.11 LTS
- 별도의 전역 Gradle 설치는 필요하지 않습니다.

## 3. Git 및 GitHub 정보

| 항목 | 현재 값 |
|---|---|
| Git 사용자 이름 | `SangEunHong` |
| Git 이메일 | `11***@users.noreply.github.com` |
| 로컬 저장소 전용 이름/이메일 | 미설정, 전역 설정을 사용합니다. |
| 현재 브랜치 | `main` |
| 원격 저장소 | `origin` |
| 원격 URL | `https://github.com/SangEunHong/BeautyShelf.git` |
| 마지막 커밋 | `9104f104b39d464c917290d790804c92518df466` |
| 마지막 커밋 메시지 | `카카오 이미지 검색 품질 개선2` |
| 마지막 커밋 일시 | 2026-07-29 16:43:36 +09:00 |

새 Windows에서 Git 사용자 정보를 설정합니다.

```cmd
git config --global user.name "Git 사용자 이름"
git config --global user.email "Git 사용자 이메일"
```

저장소를 복구합니다.

```cmd
cd C:\projects
git clone https://github.com/SangEunHong/BeautyShelf.git
cd BeautyShelf
git checkout main
git status
```

현재 작업 트리에는 커밋되지 않은 변경이 있습니다. 이미지 검색 단계적 필터 완화 작업, 제품 이미지 화면 변경, README 개선, 이 복구 문서가 포함됩니다. 새 컴퓨터로 이동하기 전에는 변경 파일을 검토하고 안전한 비공개 원격 또는 별도 패치로 보존해야 합니다.

## 4. 백엔드 개발환경

### 기본 정보

| 항목 | 설정 |
|---|---|
| 경로 | `C:\projects\BeautyShelf\backend` |
| 언어 | Java 21 |
| Spring Boot | 3.3.5 |
| Gradle | Wrapper 8.10.2 |
| 기본 포트 | `${SERVER_PORT:8080}` |
| 운영 포트 | `${PORT:8080}` |
| 기본 프로필 | 별도 활성 프로필이 없으면 `application.yml` 사용 |
| 운영 프로필 | `SPRING_PROFILES_ACTIVE=prod` |
| JPA 스키마 정책 | `ddl-auto: validate` |
| 마이그레이션 | Flyway 활성화, `classpath:db/migration` |
| 최신 마이그레이션 | `V22__add_signup_valid_until_to_email_verification_codes.sql` |

### 주요 명령

```cmd
cd C:\projects\BeautyShelf\backend
.\gradlew.bat test
.\gradlew.bat build
.\gradlew.bat bootRun
```

로컬 비밀 설정을 사용하는 경우 현재 작업 디렉터리가 `backend`여야 `optional:file:./config/application-secret.yml`을 정상적으로 읽습니다.

### 비밀 설정 파일

- 로컬 파일: `backend\config\application-secret.yml`
- 예제 파일: `backend\config\application-secret.yml.example`
- 불러오기: `backend\src\main\resources\application.yml`의 `spring.config.import`
- Git 상태: 실제 `application-secret.yml`은 추적하지 않으며 `.gitignore`에 등록되어 있습니다.
- 새 Windows에서는 예제 파일을 복사한 후 실제 값을 직접 입력합니다.

```powershell
cd C:\projects\BeautyShelf
Copy-Item .\backend\config\application-secret.yml.example .\backend\config\application-secret.yml
```

입력해야 하는 비밀값 예시는 다음과 같습니다.

```text
DB_PASSWORD=<직접 입력>
JWT_SECRET=<충분히 긴 무작위 비밀키>
KAKAO_REST_API_KEY=<직접 입력>
KAKAO_CLIENT_SECRET=<직접 입력>
MAIL_PASSWORD=<로컬 SMTP를 사용할 때 직접 입력>
RESEND_API_KEY=<Resend를 사용할 때 직접 입력>
ACCOUNT_WITHDRAWAL_HMAC_SECRET=<직접 입력>
```

실제 값은 Git, README, 이 문서, 채팅 로그에 남기지 않습니다.

## 5. 프론트엔드 개발환경

| 항목 | 설정 |
|---|---|
| 경로 | `C:\projects\BeautyShelf\frontend` |
| 프레임워크 | React 18.3.1, TypeScript 5.6.3, Vite 5.4.x |
| 패키지 관리자 | npm, `package-lock.json` 사용 |
| 개발 서버 포트 | `vite.config.ts`에서 5173으로 지정 |
| 백엔드 프록시 | 개발 모드에서 `/api` → `http://localhost:8080` |
| 운영 API 주소 | `VITE_API_BASE_URL` |
| 테스트 스크립트 | 현재 `package.json`에 없음 |

### 설치 및 실행

```cmd
cd C:\projects\BeautyShelf\frontend
npm ci
npm run dev
```

### 검사 및 빌드

```cmd
cd C:\projects\BeautyShelf\frontend
npm run lint
set VITE_API_BASE_URL=https://api.example.com&& npm run build
```

PowerShell에서는 다음처럼 임시 환경변수를 지정합니다.

```powershell
$env:VITE_API_BASE_URL='https://api.example.com'
npm.cmd run build
```

로컬 개발에서 명시적인 API Base URL이 필요하면 `frontend\.env.local`을 만들 수 있습니다.

```text
VITE_API_BASE_URL=http://localhost:8080
```

`VITE_` 접두사 변수는 브라우저 번들에 노출됩니다. DB 비밀번호, JWT Secret, Kakao Client Secret, Resend API Key 같은 비밀값을 넣지 않습니다.

## 6. MySQL 환경

| 항목 | 현재 설정 |
|---|---|
| MySQL 버전 | MySQL Community Server 8.0.46 |
| 설치 경로 | `C:\Program Files\MySQL\MySQL Server 8.0\bin` |
| PATH 상태 | `mysql`, `mysqldump` 명령은 현재 PATH에서 찾지 못합니다. |
| Host | `localhost` |
| Port | `3306` |
| Database | `beautyshelf` |
| Username | `root` 기본값, 환경변수로 변경 가능 |
| JDBC URL | `jdbc:mysql://localhost:3306/beautyshelf?serverTimezone=Asia/Seoul&characterEncoding=UTF-8` |
| 문자 인코딩 | UTF-8 |
| 시간대 | Asia/Seoul |
| JPA DDL | `validate` |
| 마이그레이션 | Flyway V1~V22 |
| 백업 파일 | `C:\projects\BeautyShelf\beautyshelf_backup_20260731.sql` |
| 백업 크기 | 58,557바이트, 0바이트 아님 |
| 백업 수정 시각 | 2026-07-31 10:47:20 |

### 데이터베이스 백업

아래 명령은 비밀번호를 명령줄에 포함하지 않고 실행 중 입력받습니다.

```cmd
"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe" -h 127.0.0.1 -P 3306 -u root -p beautyshelf > "C:\projects\BeautyShelf\beautyshelf_backup_20260731.sql"
```

### 데이터베이스 복원

1. 빈 데이터베이스를 생성합니다.

```cmd
"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u root -p -e "CREATE DATABASE IF NOT EXISTS beautyshelf CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
```

2. 백업 파일을 복원합니다.

```cmd
"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u root -p beautyshelf < "C:\projects\BeautyShelf\beautyshelf_backup_20260731.sql"
```

3. 테이블 목록과 Flyway 이력을 확인합니다.

```cmd
"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u root -p -e "USE beautyshelf; SHOW TABLES; SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank DESC;"
```

백업 파일은 개인정보와 서비스 데이터를 포함할 수 있으므로 Git에 커밋하지 않습니다. 현재 `.gitignore`의 `beautyshelf_backup_*.sql` 규칙으로 보호합니다.

## 7. 환경변수와 설정 키

### 핵심 실행 변수

| 환경변수 또는 설정 키 | 사용 위치 | 용도 | 새 Windows에서 설정 필요 |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | 백엔드 실행환경 | `prod` 등 Spring Profile 선택 | 운영에서 필요 |
| `DB_URL` | 로컬 `application.yml` | 로컬 JDBC URL 재정의 | 선택 |
| `DB_USERNAME` | 로컬 `application.yml` | 로컬 DB 계정 | 선택 |
| `DB_PASSWORD` | 로컬 `application.yml` | 로컬 DB 비밀번호 | 필요 |
| `SPRING_DATASOURCE_URL` | `application-prod.yml` | 운영 JDBC URL | 운영에서 필요 |
| `SPRING_DATASOURCE_USERNAME` | `application-prod.yml` | 운영 DB 계정 | 운영에서 필요 |
| `SPRING_DATASOURCE_PASSWORD` | `application-prod.yml` | 운영 DB 비밀번호 | 운영에서 필요 |
| `SERVER_PORT` | 로컬 백엔드 | 로컬 서버 포트, 기본 8080 | 선택 |
| `PORT` | 운영 백엔드 | Railway 제공 포트, 기본 8080 | 플랫폼 제공 |
| `JWT_SECRET` | 인증 | JWT 서명 비밀키 | 필요 |
| `JWT_EXPIRATION_MILLIS` | 인증 | Access Token 만료시간 | 선택 |
| `FRONTEND_ORIGIN` | CORS | 허용할 프론트엔드 Origin 목록 | 환경별 필요 |
| `WEB_APP_URL` | 백엔드 링크 생성 | 웹 앱 기본 URL | 환경별 필요 |
| `VITE_API_BASE_URL` | 프론트엔드 | 배포된 백엔드 공개 Origin | 운영 빌드 필수 |

### Kakao 관련 변수

| 변수 | 용도 | 비밀 여부 |
|---|---|---|
| `KAKAO_REST_API_KEY` | Kakao OAuth 및 이미지 검색 REST API 인증 | 비밀 |
| `KAKAO_CLIENT_SECRET` | Kakao OAuth Client Secret | 비밀 |
| `KAKAO_REDIRECT_URI` | OAuth Redirect URI | 공개 설정 |
| `KAKAO_AUTH_BASE_URL` | Kakao 인증 API Base URL | 공개 설정 |
| `KAKAO_API_BASE_URL` | Kakao 사용자 API Base URL | 공개 설정 |
| `KAKAO_IMAGE_SEARCH_BASE_URL` | Kakao 이미지 검색 API Base URL | 공개 설정 |
| `KAKAO_CHATBOT_CHANNEL_URL` | 챗봇 채널 이동 URL | 공개 설정 |
| `KAKAO_IMAGE_SEARCH_BLOCKED_DOMAINS` | 차단 도메인 확장 설정 | 공개 설정 |
| `KAKAO_IMAGE_SEARCH_BLOCKED_SOURCES` | 차단 출처명 확장 설정 | 공개 설정 |
| `KAKAO_IMAGE_SEARCH_TRUSTED_DOMAINS` | 신뢰 판매처 우선순위 설정 | 공개 설정 |

### 이메일 및 계정 정책 변수

| 변수 | 용도 | 비밀 여부 |
|---|---|---|
| `EMAIL_PROVIDER` | `smtp` 또는 `resend` 선택 | 공개 설정 |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME` | 로컬 SMTP 연결 | 계정 정보 포함 가능 |
| `MAIL_PASSWORD` | SMTP 비밀번호 | 비밀 |
| `MAIL_FROM`, `MAIL_FROM_NAME` | 발신자 정보 | 공개 범위 검토 |
| `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS_ENABLE` | SMTP 보안 옵션 | 공개 설정 |
| `RESEND_API_KEY` | Resend HTTPS API 인증 | 비밀 |
| `RESEND_FROM_EMAIL`, `RESEND_FROM_NAME` | Resend 발신자 | 공개 범위 검토 |
| `EMAIL_VERIFICATION_EXPIRATION_MINUTES` | 인증번호 만료, 기본 5분 | 공개 설정 |
| `EMAIL_VERIFICATION_RESEND_SECONDS` | 재발송 제한 | 공개 설정 |
| `EMAIL_VERIFICATION_MAX_ATTEMPTS` | 최대 검증 횟수 | 공개 설정 |
| `EMAIL_VERIFICATION_SIGNUP_VALID_MINUTES` | 인증 완료 후 가입 허용, 기본 30분 | 공개 설정 |
| `EMAIL_VERIFICATION_LOG_CODE` | 인증번호 로그 여부, 운영 false | 공개 설정 |
| `ACCOUNT_WITHDRAWAL_HMAC_SECRET` | 탈퇴 데이터 HMAC | 비밀 |
| `ACCOUNT_REJOIN_COOLDOWN_DAYS` | 재가입 제한 기간 | 공개 설정 |
| `ACCOUNT_REJOIN_COOLDOWN_CLEANUP_CRON` | 정리 스케줄 | 공개 설정 |
| `ADMIN_BOOTSTRAP_ENABLED` | 초기 관리자 생성 여부 | 공개 설정 |
| `ADMIN_EMAIL`, `ADMIN_NICKNAME` | 초기 관리자 정보 | 개인정보 |
| `ADMIN_PASSWORD` | 초기 관리자 비밀번호 | 비밀 |
| `SWAGGER_ENABLED` | 운영 Swagger 공개 여부 | 공개 설정 |

`NAVER_CLIENT_ID`, `NAVER_CLIENT_SECRET`, `NAVER_SHOPPING_BASE_URL` 참조는 전환 이전 설정이나 문서 호환을 위해 남아 있을 수 있습니다. 카카오 이미지 검색 운영 검증 후 실제 사용처를 다시 확인하고 Railway의 불필요한 변수를 제거합니다.

## 8. Kakao Developers 설정

### 현재 로그인 흐름

1. 프론트엔드가 `GET /api/auth/kakao/login`을 호출합니다.
2. 백엔드가 Kakao 인가 URL을 생성합니다.
3. Kakao가 `KAKAO_REDIRECT_URI`로 인가 코드를 전달합니다.
4. 프론트엔드 callback 화면 `/auth/kakao/callback`이 코드를 읽습니다.
5. 프론트엔드가 `GET /api/auth/kakao/callback?code=...`을 호출합니다.
6. 백엔드가 Kakao token/user API를 호출한 뒤 BeautyShelf JWT를 발급합니다.

| 항목 | 로컬 개발 값 또는 형식 |
|---|---|
| Kakao Client ID 변수 | `KAKAO_REST_API_KEY` |
| Kakao Client Secret 변수 | `KAKAO_CLIENT_SECRET` |
| Redirect URI | `http://localhost:5173/auth/kakao/callback` |
| 프론트 callback 경로 | `/auth/kakao/callback` |
| 로그인 시작 API | `GET /api/auth/kakao/login` |
| 백엔드 callback API | `GET /api/auth/kakao/callback` |
| Web 플랫폼 사이트 도메인 | `http://localhost:5173` |

Kakao Developers에서 다음 항목을 직접 복구합니다.

- 로컬 Web 플랫폼 도메인에 `http://localhost:5173`을 등록합니다.
- Redirect URI에 `http://localhost:5173/auth/kakao/callback`을 정확히 등록합니다.
- 운영에서는 실제 Vercel 도메인의 `/auth/kakao/callback` URI를 추가합니다.
- Client Secret 사용 여부와 활성 상태는 Kakao Developers에서 직접 확인합니다.
- Redirect URI를 변경하면 Railway의 `KAKAO_REDIRECT_URI`, 프론트 callback 경로, Kakao Developers 등록값을 함께 맞춥니다.
- Kakao Client Secret과 REST API Key는 백엔드 환경에만 저장합니다.

## 9. 새 Windows에서 프로젝트 실행 순서

1. Git for Windows를 설치합니다.
2. 저장소를 Clone하고 `main` 브랜치를 Checkout합니다.
3. Eclipse Temurin JDK 21을 설치하고 `java -version`, `javac -version`을 확인합니다.
4. Node.js 24 계열을 설치하고 `node -v`, `npm -v`를 확인합니다.
5. MySQL Server 8.0과 필요하면 MySQL Workbench를 설치합니다.
6. `beautyshelf` 데이터베이스를 만들고 백업 SQL을 복원합니다.
7. `backend\config\application-secret.yml.example`을 복사해 실제 로컬 비밀값을 입력합니다.
8. 필요한 환경변수와 Kakao Developers의 로컬 Redirect URI를 설정합니다.
9. 백엔드 테스트와 빌드를 실행합니다.
10. 백엔드를 실행합니다.
11. 프론트엔드에서 `npm ci`로 의존성을 설치합니다.
12. 프론트엔드 lint와 build를 실행합니다.
13. 프론트엔드 개발 서버를 실행합니다.
14. 일반 로그인, Kakao 로그인, 제품 CRUD, 이미지 검색, 알림, 통계를 차례로 확인합니다.

```cmd
cd C:\projects\BeautyShelf\backend
.\gradlew.bat test
.\gradlew.bat build
.\gradlew.bat bootRun
```

새 터미널에서 다음을 실행합니다.

```cmd
cd C:\projects\BeautyShelf\frontend
npm ci
npm run lint
npm run dev
```

접속 주소는 로컬 프론트엔드 `http://localhost:5173`, 백엔드 `http://localhost:8080`입니다. 포트를 환경변수로 변경했다면 실행 콘솔의 실제 주소를 사용합니다.

## 10. 설치 프로그램 목록

| 프로그램 | 현재 버전 | 용도 | 새 Windows 설치 |
|---|---|---|---|
| Eclipse Temurin JDK | 21.0.11+10 | Spring Boot 빌드 및 실행 | 필수 |
| Node.js | 24.18.0 | React/Vite 빌드 및 실행 | 필수 |
| Git for Windows | 2.55.0 | 형상관리 | 필수 |
| MySQL Server | 8.0.46 | 로컬 데이터베이스 | 필수 |
| MySQL Workbench | 8.0.47 | DB 관리 GUI | 선택 |
| Visual Studio Code | 1.131.0 | 코드 편집 및 디버깅 | 권장 |
| Codex Desktop | 26.721.11231.0 | 개발 보조 및 세션 작업 | 선택 |
| GitHub CLI | 2.95.0 | GitHub 작업 | 선택 |
| GitHub Desktop | 3.6.1 | Git GUI | 선택 |
| Google Chrome | 150.0.7871.128 | 프론트엔드 테스트 | 권장 |

## 11. VS Code 및 확장 프로그램

현재 확장 목록은 `docs\vscode-extensions.txt`에 저장했습니다. Java, Gradle, ESLint, Prettier, Docker, Git Graph 관련 확장이 포함됩니다.

주요 확장:

- `vscjava.vscode-java-pack`
- `vscjava.vscode-gradle`
- `vscjava.vscode-java-test`
- `dbaeumer.vscode-eslint`
- `esbenp.prettier-vscode`
- `mhutchie.git-graph`
- `ms-azuretools.vscode-docker`

새 Windows에서 목록을 복구합니다.

```powershell
Get-Content .\docs\vscode-extensions.txt | ForEach-Object { code --install-extension $_ }
```

저장소의 `.vscode\settings.json`도 함께 적용됩니다.

## 12. Codex 환경 백업

| 항목 | 현재 위치 |
|---|---|
| Codex 설정 루트 | `%USERPROFILE%\.codex` |
| 설정 파일 | `%USERPROFILE%\.codex\config.toml` |
| 인증정보 | `%USERPROFILE%\.codex\auth.json` |
| 세션 | `%USERPROFILE%\.codex\sessions` |
| 세션 인덱스 | `%USERPROFILE%\.codex\session_index.jsonl` |
| 규칙 및 스킬 | `%USERPROFILE%\.codex\rules`, `%USERPROFILE%\.codex\skills` |
| 앱 상태 | `%USERPROFILE%\.codex\state_5.sqlite` 등 |

보안 원칙:

- `auth.json`에는 인증정보가 포함될 수 있으므로 GitHub나 일반 클라우드에 올리지 않습니다.
- `.sandbox-secrets` 및 인증 관련 상태 파일도 일반 백업 대상에서 제외합니다.
- 새 Windows에서는 Codex에 다시 로그인하는 방식을 권장합니다.
- 세션 기록을 보존하려면 `sessions`, `session_index.jsonl`, `rules`, `skills`, `AGENTS.md`를 암호화된 개인 저장소에 백업합니다.
- `config.toml`은 외부 연결 설정을 포함할 수 있으므로 내용을 검토하고 민감한 항목을 제거한 뒤 백업합니다.
- `.codex` 폴더를 BeautyShelf 저장소 안으로 복사하거나 커밋하지 않습니다.

## 13. 현재 프로젝트 진행 상태

### 완료한 작업

- 일반 회원가입·로그인, JWT 인증, Kakao 로그인과 계정 연결을 구현했습니다.
- 사용자 정보, 약관, 알림 설정, 계정 탈퇴 및 관리자 기능을 구성했습니다.
- Category, Product, ProductUnit을 분리하고 제품과 실제 보유분을 개별 관리합니다.
- 유통기한, 개봉일, 개봉 후 사용기한, D-Day와 상태 이력을 관리합니다.
- AcquisitionEvent 기반 추가 등록과 명시적 재구매 표시를 구현했습니다.
- 대시보드, 제품 목록·상세·등록, 알림, 통계, 챗봇 화면을 구현했습니다.
- Kakao 이미지 검색, 출처 차단, URL 접근 검증, 직접 이미지 주소 검증을 적용했습니다.
- Railway Backend, Railway MySQL, Vercel Frontend 배포 설정과 `DEPLOYMENT.md`를 작성했습니다.
- SMTP와 Resend HTTPS API를 선택하는 메일 발송 구조를 구성했습니다.

### 진행 중인 작업

- Kakao 이미지 검색 후보 부족 문제를 해결하기 위해 STRICT/BALANCED/RECOVERY 단계로 필터를 완화하는 변경이 커밋되지 않은 상태입니다.
- 검색어를 최대 3개, 검색어당 최대 2페이지로 확장하고 전체 Kakao 호출을 최대 6회로 제한하는 로직을 보완하고 있습니다.
- 원본 `image_url` 실패 시 `thumbnail_url`을 검증하는 fallback과 기존 선택 이미지 재사용을 보완하고 있습니다.
- 제품 등록·상세 화면의 0~3개 후보 및 직접 이미지 주소 UX 변경이 커밋되지 않은 상태입니다.
- 루트 `README.md`의 포트폴리오형 프로젝트 설명이 커밋되지 않은 상태입니다.

### 미구현 또는 보완 필요

- 이메일 인증 완료 후 회원가입 허용시간 30분과 인증번호 만료 5분의 검증 경로를 완전히 분리해야 합니다. 현재 가입 검증 경로에서 기존 코드 만료시각을 다시 확인하는 구간이 남아 있습니다.
- 프론트엔드 자동 테스트 스크립트가 없어 핵심 사용자 흐름의 회귀 테스트가 부족합니다.
- `StatisticsMySqlIntegrationTest`의 기대 Flyway 버전이 최신 V22와 일치하는지 점검해야 합니다.
- 외부 이미지 URL은 원본 사이트의 삭제·차단에 영향을 받으므로 영구 이미지 저장소 전략이 필요합니다.
- Railway/Vercel staging에서 Kakao 로그인, Resend 메일, 이미지 검색을 실제 환경변수로 검증해야 합니다.
- `ProductList` 상세 조회 fan-out과 일부 통계 상태 로그 조회의 성능을 운영 데이터 규모에서 점검해야 합니다.

소스의 `TODO`, `FIXME`, `HACK`, `XXX` 표시는 현재 검색되지 않았습니다. 미완성 작업은 위의 작업 트리와 테스트·운영 검증 항목으로 관리합니다.

## 14. 해결되지 않은 오류와 검증 상태

| 영역 | 문제 또는 검증 항목 | 현재 상태 | 재현 또는 확인 방법 | 다음 조치 |
|---|---|---|---|---|
| Backend test | 전체 단위 테스트 | 통과, 2026-07-31 | `backend\.\gradlew.bat test` | 변경 후 재실행 |
| Backend build | Spring Boot 빌드 | 통과, 2026-07-31 | `backend\.\gradlew.bat build` | 배포 전 재실행 |
| Frontend lint | ESLint | 오류 0, 경고 1 | `npm run lint` | `NotificationContext.tsx:97` Fast Refresh 경고 분리 검토 |
| Frontend build | TypeScript + Vite production build | 통과, 103 modules | 예시 `VITE_API_BASE_URL`로 `npm run build` | 실제 배포 URL로 재검증 |
| 이메일 인증 | 인증 성공 후 가입 허용시간 | 보완 필요 | code 만료 후 30분 이내 가입 테스트 | 가입 검증에서 code expiry 재검사 제거 및 테스트 보강 |
| 이미지 검색 | 단계적 필터 완화 | 개발 중 | mock 기반 0~3개 후보 테스트 | 변경 검토 후 커밋 전 전체 회귀 테스트 |
| Kakao/Resend | 실제 외부 서비스 | 환경 의존으로 실행 확인 불가 | staging 환경변수 구성 후 smoke test | 실제 키는 플랫폼에만 입력 |
| MySQL CLI | PATH | PATH에서 명령 실행 불가 | `where mysql` | MySQL bin을 PATH에 추가하거나 전체 경로 사용 |
| Codex CLI | 버전 명령 | 접근 오류 | `codex --version` | Desktop 앱 재로그인/설치 경로 확인, 앱 버전은 확인됨 |

## 15. 다음에 진행할 작업

### 바로 이어서 할 작업

1. **이미지 검색 단계적 완화 변경 검토**  
   현재 상태: 구현 중  
   해야 할 일: STRICT/BALANCED/RECOVERY 단계, 페이지 확장, thumbnail fallback, 기존 이미지 재사용을 테스트와 함께 검토합니다.  
   완료 기준: 차단 출처·SSRF 방어를 유지하면서 0~3개 후보가 계약대로 반환되고 전체 테스트가 통과합니다.  
   관련 파일: `backend/src/main/java/com/beautyshelf/productimage`, `ProductRepository.java`, 제품 등록·상세 페이지  
   우선순위: 높음

2. **이메일 인증 5분/30분 정책 분리**  
   현재 상태: 보완 필요  
   해야 할 일: 인증 완료 후 회원가입 검증에서 `signupValidUntil`만 사용하고 code 만료시각을 재검사하지 않도록 수정합니다.  
   완료 기준: 인증코드는 5분, 인증 완료 기록은 30분 동안 가입에 사용되며 소비 후 재사용할 수 없습니다.  
   관련 파일: 이메일 인증 Service, Entity, Repository와 회원가입 테스트  
   우선순위: 높음

3. **현재 작업 트리 보존**  
   현재 상태: 다수 파일 미커밋  
   해야 할 일: 비밀·백업 파일 제외를 재확인하고 변경 diff를 기능 단위로 검토합니다.  
   완료 기준: 복구 전 안전한 저장 위치에 코드 변경이 보존되고 SQL·비밀파일은 제외됩니다.  
   우선순위: 높음

### 핵심 기능 완성을 위한 작업

- 이미지 검색 실패와 후보 부족을 구분하는 로그·지표를 정리합니다.
- 신뢰 목록과 차단 목록의 운영 설정 방식을 문서화하고 테스트 데이터를 확장합니다.
- 프론트엔드 인증, 제품 등록, 이미지 선택, 알림, 통계 흐름의 자동 테스트를 도입합니다.
- Flyway V22를 포함한 빈 MySQL 통합 검증을 최신 테스트 기준과 맞춥니다.

### 품질 및 배포를 위한 작업

- Railway와 Vercel staging 환경에서 CORS, Kakao OAuth callback, Resend, Kakao 이미지 검색을 smoke test합니다.
- 운영 DB 백업·복원 절차와 비용 제한을 실제 플랫폼에서 확인합니다.
- 외부 이미지 URL 장기 보존 위험을 해결할 object storage 도입 여부를 설계합니다.
- API 오류율, 스케줄러 실패, 외부 API timeout을 관찰할 운영 로깅·모니터링을 보강합니다.

## 16. 새 Windows 복구 체크리스트

### 설치

- [ ] Windows 업데이트
- [ ] Git 설치
- [ ] Java 21 JDK 설치
- [ ] Node.js 24 설치
- [ ] MySQL Server 8.0 설치
- [ ] 개발 IDE 설치
- [ ] Codex 설치 및 로그인

### 프로젝트 복구

- [ ] BeautyShelf 저장소 Clone
- [ ] `main` 또는 인수인계된 작업 브랜치 Checkout
- [ ] 커밋되지 않은 작업의 별도 백업 복원
- [ ] `backend/config/application-secret.yml` 복구
- [ ] 환경변수 설정
- [ ] MySQL `beautyshelf` 데이터베이스 생성
- [ ] `beautyshelf_backup_20260731.sql` 복원
- [ ] 백엔드 테스트 및 빌드
- [ ] 프론트엔드 `npm ci`
- [ ] 프론트엔드 lint 및 빌드
- [ ] VS Code 확장 목록 복구

### 실행 검증

- [ ] 백엔드 실행
- [ ] 프론트엔드 실행
- [ ] 일반 회원가입·로그인 확인
- [ ] 이메일 인증과 비밀번호 재설정 확인
- [ ] Kakao 로그인 확인
- [ ] 제품 등록 확인
- [ ] 제품 조회·수정·삭제 확인
- [ ] 동일 제품 추가와 명시적 재구매 확인
- [ ] 이미지 검색과 직접 이미지 주소 확인
- [ ] 데이터베이스 저장 확인
- [ ] 알림과 통계 확인
- [ ] Kakao 챗봇 연결 확인
- [ ] 관리자 기능 확인

## 보안 점검 요약

- 실제 `application-secret.yml`은 존재하지만 Git에서 추적하지 않습니다.
- `.env`, `.env.local`, `auth.json`, `.codex/`, 백업 SQL은 `.gitignore`로 보호합니다.
- `docs/vscode-extensions.txt`에는 확장 ID만 포함합니다.
- 이 문서에는 DB 비밀번호, JWT Secret, Kakao Key, Resend Key, 토큰, OAuth 인증정보를 기록하지 않았습니다.
- 비밀값은 새 Windows에서 비밀관리 도구 또는 로컬 전용 설정 파일에 직접 입력합니다.