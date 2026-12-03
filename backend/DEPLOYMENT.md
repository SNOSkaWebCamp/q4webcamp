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

## Free hosted demo (Render + Neon + Gmail)

The production Docker image serves the Vue frontend and Ktor API from one Render web service. Render Free sleeps after 15 minutes without traffic, so the first request after a pause can take about a minute. It also blocks SMTP ports 25, 465, and 587. To preserve Gmail as the sender without a paid host or app password, this repository includes an optional Google Apps Script HTTPS mail relay in `deployment/google-apps-script/Code.gs`. The relay runs as the deploying Gmail account and requires a shared high-entropy token. It sends only six-digit ZooCRM verification codes and does not log request content.

The account owner must authorize the script to send email and deploy it as a web app accessible to anonymous callers; the token protects the endpoint. This is a public endpoint, so keep its URL and token in Render's environment secrets and never commit the token. A consumer Gmail account has a quota of 100 email recipients per day through Apps Script; quotas can change. Neon Free has usage quotas (currently 100 CU-hours and 1 GB per project per month); check current provider limits before inviting real users. The Neon project created for the deployment is named `my-first-project` in AWS US East 2 (Ohio). Render Free has usage limits; Render notes that exceeding included outbound bandwidth may incur supplemental charges.

### Deployment steps

1. In Apps Script while signed into the Gmail account that should send ZooCRM mail, create a project and paste `deployment/google-apps-script/Code.gs`. In Project Settings, add Script Property `API_TOKEN` with a randomly generated secret of at least 32 characters. Do not put this token in the script source.
2. Deploy the Apps Script as a Web App: execute as the deploying account, access for anyone including anonymous callers. Complete Google's authorization prompt yourself. Copy the deployed `/exec` URL.
3. Create a Render Blueprint from the repository's `main` branch and use `render.yaml`. Choose only the Free web plan. Set the required variables in Render's secret/environment settings; no SMTP credentials are needed:

   | Variable | Hosted value |
   | --- | --- |
   | `DB_JDBC_URL` | Neon JDBC URL with `sslmode=require` |
   | `DB_USERNAME` | Neon database user |
   | `DB_PASSWORD` | Neon database password (secret) |
   | `JWT_SECRET` | Render generates a fresh 256-bit secret from `render.yaml` |
   | `CORS_ALLOWED_ORIGINS` | Exact Render HTTPS origin, without a trailing slash |
   | `GOOGLE_APPS_SCRIPT_URL` | Deployed Apps Script `/exec` URL |
   | `GOOGLE_APPS_SCRIPT_TOKEN` | The same secret as Apps Script `API_TOKEN` |

4. Configure the Render service to build the repository root with `backend/Dockerfile`; `render.yaml` contains this and the `/api/v1/health` health check. Render supplies the public HTTPS address after creation; set `CORS_ALLOWED_ORIGINS` to that exact origin and redeploy. The frontend and API share the same origin, so there is no separate Vite proxy.
5. After deploy, check `/api/v1/health`, then test registration email, confirmation, login, and owner/admin flows. The Neon database starts empty; local users and test data are not copied. Migrations run when the backend starts.

The current SMTP transport remains the default for local Mailpit/Gmail use. `MAIL_TRANSPORT=GOOGLE_APPS_SCRIPT` selects the HTTPS relay. Do not place production secrets in this document, a commit, or a chat message.

## Session renewal

Login and registration confirmation return both `token` and `refreshToken`. The frontend stores both in the current browser tab's session storage. When a protected request receives `401`, it rotates the refresh token through `POST /api/v1/auth/refresh`, saves the replacement pair, and retries the original request once. Refresh tokens rotate on every use and remain valid for 30 days. Logging out calls `POST /api/v1/auth/logout` to revoke the current refresh token. If refresh fails because the token expired or was revoked, the frontend clears the session and returns to login.
