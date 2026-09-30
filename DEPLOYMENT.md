# BeautyShelf Deployment Guide

BeautyShelf is deployed as a monorepo with a Vercel frontend, a Railway
backend, and Railway MySQL. This guide contains example shapes only. Never put
production credentials in this repository.

## Security gate

Before connecting the repository to a deployment platform:

1. Confirm `git status` does not include `application-secret.yml`, `.env`,
   dumps, certificates, private keys, uploads, or build output.
2. Scan the current tree and Git history with an approved secret scanner.
3. Revoke or rotate every credential that ever appeared in Git history.
4. Keep the GitHub repository private until historical secret cleanup has been
   reviewed.
5. Never place a backend secret in a variable whose name begins with `VITE_`.

The datasource password previously found in commit
`c1f9996549c093a67c792b7c4ddb0a7c1df18166` is `ROTATED / RESOLVED`. Its old
value must not be restored or reused. Before making the repository public,
review a separately approved history rewrite and coordinate it with every
contributor. This preparation does not rewrite Git history.

The same historical example file contains literal-shaped values under
`app.jwt.secret`, `app.kakao.rest-api-key`, `app.kakao.client-secret`,
`app.naver.shopping.client-id`, and `app.naver.shopping.client-secret`. They do
not match the current ignored local configuration, but their external
revocation status cannot be proven from this repository. Confirm that they are
test placeholders or revoked credentials before production deployment.

## Railway backend

Create a Railway project, add MySQL, and add a backend service from the GitHub
repository.

- Root Directory: `/backend`
- Builder: Dockerfile auto-detection
- Dockerfile: `backend/Dockerfile`
- Start command: none; the image entrypoint runs the Spring Boot jar
- Health check path: `/api/health`
- Public domain: create one for the backend service only
- Spring profile: `prod`

The image uses Java 21, builds the exact Spring Boot jar in a separate stage,
runs as an unprivileged user, and does not copy local secret files.

### Railway MySQL private connection

Use Railway reference variables from the MySQL service. If that service is
named `MySQL`, configure these backend variables:

```text
SPRING_DATASOURCE_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?serverTimezone=Asia/Seoul&characterEncoding=UTF-8
SPRING_DATASOURCE_USERNAME=${{MySQL.MYSQLUSER}}
SPRING_DATASOURCE_PASSWORD=${{MySQL.MYSQLPASSWORD}}
```

Use the actual Railway service name in place of `MySQL`. Keep database traffic
on Railway private networking and do not configure the backend with the public
TCP proxy URL. Flyway runs at startup and JPA uses `ddl-auto=validate`.

## Environment variables

| Variable | Platform | Secret | Source | Example format | Frontend exposure |
| --- | --- | --- | --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Railway backend | No | Fixed setting | `prod` | No |
| `PORT` | Railway backend | No | Railway injected | `8080` | No |
| `SPRING_DATASOURCE_URL` | Railway backend | Yes | Railway MySQL references | `jdbc:mysql://<private-host>:3306/<db>?...` | Never |
| `SPRING_DATASOURCE_USERNAME` | Railway backend | Yes | `${{MySQL.MYSQLUSER}}` | `[REDACTED]` | Never |
| `SPRING_DATASOURCE_PASSWORD` | Railway backend | Yes | `${{MySQL.MYSQLPASSWORD}}` | `[REDACTED]` | Never |
| `JWT_SECRET` | Railway backend | Yes | Independent secret, at least 32 bytes | `[REDACTED]` | Never |
| `ACCOUNT_WITHDRAWAL_HMAC_SECRET` | Railway backend | Yes | Independent secret, at least 32 characters | `[REDACTED]` | Never |
| `FRONTEND_ORIGIN` | Railway backend | No | Vercel origins, comma-separated | `https://your-frontend.vercel.app` | Yes |
| `WEB_APP_URL` | Railway backend | No | Production frontend origin | `https://your-frontend.vercel.app` | Yes |
| `KAKAO_REST_API_KEY` | Railway backend | Sensitive | Kakao Developers; Kakao login and image search | `[REDACTED]` | Do not expose here |
| `KAKAO_IMAGE_SEARCH_BASE_URL` | Railway backend | No | Optional Kakao API override | `https://dapi.kakao.com` | No |
| `KAKAO_IMAGE_SEARCH_TRUSTED_DOMAINS` | Railway backend | No | Comma-separated trusted image source domains | `oliveyoung.co.kr,amoremall.com` | No |
| `KAKAO_IMAGE_SEARCH_BLOCKED_DOMAINS` | Railway backend | No | Comma-separated editorial or community domains excluded from image candidates | `wkorea.com,vogue.co.kr` | No |
| `KAKAO_IMAGE_SEARCH_BLOCKED_SOURCES` | Railway backend | No | Comma-separated normalized source names excluded from image candidates | `wkorea,vogue` | No |
| `KAKAO_CLIENT_SECRET` | Railway backend | Yes | Kakao Developers | `[REDACTED]` | Never |
| `KAKAO_REDIRECT_URI` | Railway backend | No | Frontend callback URL | `https://your-frontend.vercel.app/auth/kakao/callback` | Yes |
| `NAVER_CLIENT_ID` | Railway backend | Deprecated sensitive | Legacy image search; remove after Kakao search validation | `[REDACTED]` | Never |
| `NAVER_CLIENT_SECRET` | Railway backend | Deprecated secret | Legacy image search; remove after Kakao search validation | `[REDACTED]` | Never |
| `MAIL_HOST` | Railway backend | No | Mail provider | `smtp.example.com` | No |
| `MAIL_PORT` | Railway backend | No | Mail provider | `587` | No |
| `MAIL_USERNAME` | Railway backend | Yes | Mail provider | `[REDACTED]` | Never |
| `MAIL_PASSWORD` | Railway backend | Yes | Mail provider | `[REDACTED]` | Never |
| `MAIL_FROM` | Railway backend | No | Verified sender | `no-reply@example.com` | No |
| `MAIL_FROM_NAME` | Railway backend | No | Display name | `BeautyShelf` | No |
| `KAKAO_CHATBOT_CHANNEL_URL` | Railway backend | No | Kakao channel | `https://pf.kakao.com/...` | Yes |
| `SWAGGER_ENABLED` | Railway backend | No | Deployment setting | `false` | No |
| `ADMIN_BOOTSTRAP_ENABLED` | Railway backend | No | One-time setup only | `false` | No |
| `ADMIN_EMAIL` | Railway backend | Sensitive | Administrator | `[REDACTED]` | Never |
| `ADMIN_PASSWORD` | Railway backend | Yes | Administrator | `[REDACTED]` | Never |
| `ADMIN_NICKNAME` | Railway backend | No | Administrator | `BeautyShelf Admin` | No |
| `VITE_API_BASE_URL` | Vercel frontend | No | Railway public backend URL | `https://your-backend.up.railway.app` | Yes |

Seal secrets in Railway after validation. Keep
`EMAIL_VERIFICATION_LOG_CODE=false` in production. Kakao image search reuses
`KAKAO_REST_API_KEY`; it fails with a clear service error if the key is missing
or Kakao is unavailable. Keep any existing Railway `NAVER_*` variables until
Kakao image candidate search has been validated, then remove them. Mail variables
are required for real signup and password-recovery email delivery. If `ADMIN_BOOTSTRAP_ENABLED=true`, supply all admin values once,
confirm creation, then disable it.

## Vercel frontend

Import the same Git repository as a Vercel project.

- Root Directory: `frontend`
- Framework Preset: Vite
- Install Command: Vercel's detected npm install
- Build Command: `npm run build`
- Output Directory: `dist`
- Public environment variable: `VITE_API_BASE_URL`

Set `VITE_API_BASE_URL` separately for Preview and Production and omit a
trailing slash:

```text
VITE_API_BASE_URL=https://your-backend.up.railway.app
```

The production build fails if it is missing. Vite embeds this value in the
browser bundle, so an environment-variable change requires a new deployment.
Every `VITE_` variable is public. Never put JWT, database, Kakao client-secret,
Railway/Vercel tokens, object-storage secrets, or private keys in one.

`frontend/vercel.json` rewrites SPA routes to `index.html`. Vercel gives
existing static files precedence, so generated assets are still served
directly.

The production build also places an enforcing CSP meta tag before application
scripts. Its `connect-src` uses the exact `VITE_API_BASE_URL` origin from that
build; Preview and Production must each be rebuilt when their API origin
changes. It permits the existing Google Fonts stylesheet/font hosts, HTTPS
product images and the local OCR image preview (`blob:`). The Vercel response
adds `frame-ancestors 'none'` and other security headers. Check the deployed
HTML, response headers and browser console after deployment; the Vite dev
server does not use the production CSP.

## CORS and Kakao login

Kakao authorization uses this frontend callback:

```text
https://your-frontend.vercel.app/auth/kakao/callback
```

Kakao redirects the browser to that React route. The frontend extracts the
authorization code and calls:

```text
GET https://your-backend.up.railway.app/api/auth/kakao/callback?code=...
```

The backend exchanges the code using the same `KAKAO_REDIRECT_URI`. In Kakao
Developers:

1. Register the production frontend web domain.
2. Register the exact frontend callback URI, including scheme and path.
3. Confirm the requested `redirect_uri` exactly matches the registered value.
4. Store `KAKAO_CLIENT_SECRET` only in Railway backend variables.

Set `FRONTEND_ORIGIN` to exact HTTP(S) origins without paths. Multiple
controlled Preview origins may be comma-separated. Trailing slashes are
normalized and wildcard origins are rejected.

## Product images

BeautyShelf does not upload image bytes to the backend filesystem. It stores an
external URL in MySQL, selected from Kakao Image Search or entered directly.
Railway redeploys therefore do not delete product image data.

Remote images can still expire, reject hotlinking, change, or disappear.
Staging is suitable with that limitation. Before broad public production,
consider durable object storage and source/licensing metadata. This preparation
does not add or migrate object storage.

## Deployment sequence

1. Review security findings and confirm old credentials are revoked.
2. Push reviewed code to a private GitHub repository.
3. Create a Railway project.
4. Add Railway MySQL.
5. Connect a backend service to the GitHub repository.
6. Set backend Root Directory to `/backend`.
7. Add Railway references and backend secrets.
8. Set health check path to `/api/health`.
9. Generate only the backend public domain.
10. Create a Vercel project from the same repository.
11. Set Vercel Root Directory to `frontend`.
12. Add `VITE_API_BASE_URL` for Preview and Production.
13. Deploy the frontend.
14. Put the final Vercel origin in `FRONTEND_ORIGIN` and `WEB_APP_URL`.
15. Register the exact Kakao web domain and redirect URI.
16. Redeploy backend and frontend after variable changes.
17. Run the smoke tests.
18. Enable Railway MySQL backups and set usage/cost limits.

## Smoke tests

1. `GET /api/health` returns HTTP 200 without authentication.
2. Swagger and `/v3/api-docs` are unavailable with
   `SWAGGER_ENABLED=false`.
3. Signup email delivery works and verification codes are absent from logs.
4. General login and authenticated API calls work.
5. Kakao login returns through the frontend callback.
6. A disallowed Origin receives no CORS permission.
7. Product registration, image URL selection, notifications, and statistics
   work.
8. Flyway reaches the latest migration and JPA validation succeeds.
9. Direct navigation to a nested Vercel route does not return 404.

## Local verification

Run without writing production secrets to files:

```powershell
Set-Location backend
.\gradlew.bat test
.\gradlew.bat build

Set-Location ..\frontend
npm.cmd run lint
$env:VITE_API_BASE_URL='https://api.example.com'
npm.cmd run build
Remove-Item Env:VITE_API_BASE_URL
```

Inspect `frontend/dist` for secret key names, credential values, and accidental
localhost API URLs before uploading it.

## Resend email delivery

Local development keeps SMTP by setting EMAIL_PROVIDER=smtp and the existing
MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD, MAIL_FROM, and
MAIL_FROM_NAME variables.

Railway production uses EMAIL_PROVIDER=resend. Add these Railway backend
variables only there:

- RESEND_API_KEY: Resend API key. Secret.
- RESEND_FROM_NAME: display name, for example BeautyShelf.
- RESEND_FROM_EMAIL: sender address verified by Resend.
- EMAIL_VERIFICATION_LOG_CODE: false.

Keep the current MAIL_* variables and Gmail app password until signup and
password-reset mail both work through Resend. After that validation, the
Railway MAIL_* variables and Gmail app password can be removed.

A Resend test sender can restrict delivery to the account owner. Sending to
actual users requires a verified sender domain and sender address in Resend.
Never put RESEND_API_KEY in frontend variables or this repository.
