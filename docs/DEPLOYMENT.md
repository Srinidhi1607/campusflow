# Free deployment and migration

No resources have been provisioned and no paid plan is authorized. The portable deployment is a single Spring Boot container serving the React build, plus managed PostgreSQL and Redis. Sites can optionally host the frontend separately; it cannot execute Spring Boot.

## Suggested free setup

1. Push this repository to your own GitHub account. Never commit `.env`, `.local`, database dumps, or secrets.
2. Create **Neon Free** PostgreSQL. Copy the pooled host and credentials into the host's secret dashboard, not the frontend or source code.
3. Create **Upstash Redis Free**. Choose its Redis protocol connection (not the REST endpoint). Use a TLS `rediss://default:PASSWORD@HOST:PORT` URL. Percent-encode special characters in the password.
4. Create a **Render Free web service** from the repository using the Dockerfile or supplied Blueprint. Set only the Free plan. The container serves the entire application; you do not need another frontend deployment.
5. Fill in environment variables below. Deploy and verify `/actuator/health`, login, officer provisioning, posting approval, application submission, and scheduling on the actual URL.

| Variable | Value |
|---|---|
| `DATABASE_URL` | `jdbc:postgresql://NEON_POOLER_HOST:5432/DB_NAME?sslmode=require` |
| `DATABASE_USERNAME` | Neon database username |
| `DATABASE_PASSWORD` | Neon database password |
| `REDIS_URL` | Upstash `rediss://...` connection string |
| `JWT_SECRET` | Random secret of at least 32 bytes; Blueprint can generate it |
| `BOOTSTRAP_EMAIL` | Your initial officer account email |
| `BOOTSTRAP_PASSWORD` | Strong initial officer password, at least 12 characters |
| `ALLOWED_ORIGINS` | Exact HTTPS app origin; comma-separated if using a separate frontend |
| `DEMO_ENABLED` | `false` |
| `CACHE_ENABLED` | `true` |

The bootstrap creates an officer only if that email does not already exist. After first login, change the password in the account menu and remove the bootstrap password from hosting configuration. Never turn on demo seeding to create a production administrator.

## Free-tier limits

Official pages checked on 2026-09-24:

- [Render Free](https://render.com/docs/free): free services sleep after 15 idle minutes; startup can take around a minute. The free PostgreSQL product expires after 30 days, so it is not the proposed persistent database. Render documents bandwidth/build quotas and possible charges with a payment method; use no payment method or appropriate spend limits and do not upgrade. Free services are intended for hobby/demo usage, not an uptime guarantee.
- [Neon pricing](https://neon.com/pricing): select the Free tier in your account and verify its current storage/compute quota before publishing. Do not select a paid plan or assume unlimited database capacity.
- [Upstash Free Redis](https://upstash.com/pricing/redis): the reviewed page lists 256 MB data, 500K monthly commands, and 10 GB bandwidth. Choose Free, not Pay as You Go.

These are provider limits, not guarantees that an app can run at unlimited scale for free. No artificial keep-alive traffic is configured. If quotas are exhausted, accept the free-tier interruption rather than upgrading automatically.

## Separate frontend, including Sites

Build React with `VITE_API_URL=https://your-spring-api.example` and upload `frontend/dist` to the static host. Add its exact origin to backend `ALLOWED_ORIGINS`. Keep API secrets entirely on the backend. This must point to a live HTTPS backend; a frontend-only publication is not a working full-stack deployment. Bearer tokens are sent in authorization headers, not cookies.

## Move to a different cloud

1. Export PostgreSQL with `pg_dump` using your provider's supported connection.
2. Restore with `pg_restore` on the new provider; keep the Flyway history with your data.
3. Deploy the same Dockerfile on any Java/container-capable host.
4. Replace the database and Redis connection secrets and update allowed origins.
5. Redis is disposable cache data, so no Redis migration is required.
6. Rebuild the frontend only if the API origin changes for a split-host deployment. The combined image uses relative `/api` calls.
7. Test sign-in, role boundaries, application transitions, and calendar downloads before directing users to the new URL.

Keep the JWT secret stable to preserve existing sessions, or rotate it intentionally to invalidate them. Back up PostgreSQL before changing schema or providers.
