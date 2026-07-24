# BeautyShelf

BeautyShelf is a cosmetics expiration-date management web app.

This repository currently contains step 1 only:

- Spring Boot backend skeleton
- React + TypeScript + Vite frontend skeleton
- MySQL + Flyway category schema
- Health and category read APIs

Secrets must be kept out of git. Copy `backend/config/application-secret.yml.example`
to the ignored `backend/config/application-secret.yml`, or copy
`frontend/.env.example` to an ignored frontend environment file, and fill local
values as needed.

Deployment preparation and the manual Railway/Vercel setup sequence are documented in [DEPLOYMENT.md](DEPLOYMENT.md).
