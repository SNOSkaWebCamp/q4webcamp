# Backend deployment

## Local mail

The local Compose file starts PostgreSQL and Mailpit. Keep `SMTP_HOST=127.0.0.1`, port `1025`, and leave `SMTP_USERNAME`/`SMTP_PASSWORD` empty when running the backend on the host. Mailpit's inbox is available at `http://localhost:8025`.

## Gmail SMTP

Use the full Gmail address for both `SMTP_USERNAME` and `SMTP_FROM`. Set `SMTP_HOST=smtp.gmail.com`, `SMTP_PORT=587`, `SMTP_STARTTLS=true`, `SMTP_STARTTLS_REQUIRED=true`, and `SMTP_SSL=false`. Put a Google App Password in `SMTP_PASSWORD`; do not put the regular Google account password there. Google requires 2-Step Verification to create an App Password. The account may not offer App Passwords if it is managed by an organization or has Advanced Protection enabled.

Generate a fresh application secret for production, for example with `openssl rand -base64 48`. Copy `.env.example` to `.env`, replace every placeholder, set the production web origin in `CORS_ALLOWED_ORIGINS`, and do not commit `.env`.

## Production Compose

The app image builds the frontend, packages its static files into the Ktor distribution, runs on a non-root account, and publishes port 8080 only on the host loopback address. Put a TLS reverse proxy in front of it and point that proxy to `127.0.0.1:8080`.

After configuring `.env`, start the production stack from the repository root:

```powershell
docker compose --env-file .env -f docker-compose.prod.yml up -d --build
```

Check the app and database:

```powershell
docker compose --env-file .env -f docker-compose.prod.yml ps
docker compose --env-file .env -f docker-compose.prod.yml logs --tail 100 backend
```

The production Compose file does not publish the PostgreSQL port and does not start Mailpit. Database migrations run on application startup.

## Session renewal

Login and registration confirmation return both `token` and `refreshToken`. The frontend stores both in the current browser tab's session storage. When a protected request receives `401`, it rotates the refresh token through `POST /api/v1/auth/refresh`, saves the replacement pair, and retries the original request once. Refresh tokens rotate on every use and remain valid for 30 days. Logging out calls `POST /api/v1/auth/logout` to revoke the current refresh token. If refresh fails because the token expired or was revoked, the frontend clears the session and returns to login.
