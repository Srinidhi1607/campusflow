# CampusFlow

A working campus placement and internship platform using **Java 17 / Spring Boot 3.5, React 19 / TypeScript, PostgreSQL, Redis, and JWT**. No paid APIs, AI subscriptions, or commercial UI components are required.

## Try it locally on Windows

Prerequisites: Java 17+, Maven 3.9+, Node.js 22.13+, and PowerShell 7 (`pwsh`).

```powershell
pwsh -File scripts/Start-Local.ps1
```

Open **http://127.0.0.1:5173**. The login screen has Student, Recruiter, and Officer demo buttons. All three use genuine backend authentication and separate role permissions.

| Demo role | Email | Password |
|---|---|---|
| Student | student@campusflow.demo | CampusFlowDemo!2026 |
| Recruiter | recruiter@campusflow.demo | CampusFlowDemo!2026 |
| Placement officer | officer@campusflow.demo | CampusFlowDemo!2026 |

These are deliberately public, local-only sample credentials. The companies, people, opportunities, and resume link in the demo are fictional/sample data. Do not enable the demo on a public deployment. Existing seeded dates are not rewritten on restart.

The local launcher starts a **real PostgreSQL 14.22** instance supplied by the test-scoped Zonky package, plus an isolated **Redis 7.4.7 community Windows build**. Redis's downloaded archive is verified against its published SHA-256. No Windows services or administrator installation are needed. Application/data ports bind to loopback; local PostgreSQL uses development trust authentication. Never expose these local processes to a network.

| Component | Local address |
|---|---|
| React | http://127.0.0.1:5173 |
| Spring Boot | http://127.0.0.1:8087 |
| Health | http://127.0.0.1:8087/actuator/health |
| PostgreSQL | 127.0.0.1:54329 / postgres |
| Redis | 127.0.0.1:63799 |

Runtime files, database, process IDs, and generated JWT secret live in ignored `.local/`. Logs are in the same folder when started through the script. The JWT secret persists across restarts. To stop safely:

```powershell
pwsh -File scripts/Stop-Local.ps1
```

The stop script only handles its recorded processes after checking their start times. Database data is retained. If you started services manually, stop them from their original terminals.

## Features

- **Students:** account registration, academic profile, HTTPS resume link, eligibility explanations, searchable/filterable opportunities, bookmarks, transactional applications, immutable profile snapshots, timelines, withdrawal and offer acceptance.
- **Recruiters:** officer-provisioned accounts, opportunity submission, owned applicant lists, shortlisting/rejection/offers, interview scheduling and cancellation.
- **Placement officers:** approval/rejection of postings, direct publishing, campus-wide applications and interviews, recruiter account creation.
- **Shared:** responsive interface, live statistics, application CSV export, interview `.ics` export, loading/empty/error states, password changes and sign-out revocation.
- **Backend:** BCrypt password hashing, one-hour signed JWTs, database-backed token revocation, request validation, CORS allowlist, SQL parameterization, Flyway migrations, database uniqueness constraints, transactional workflow checks, conflict-safe interview scheduling.
- **Redis:** per-user and per-role dashboard caching with a 30-second TTL. Redis failures fall back to PostgreSQL; core workflows do not depend on cached authorization or eligibility. Dashboard totals can lag by up to 30 seconds; transactional lists are live.

## Workflow

1. An officer creates a recruiter account. Recruiters cannot self-register or choose an elevated role.
2. A recruiter posts a role, which stays pending until an officer publishes it.
3. A student completes their profile. The backend checks CGPA, department, graduation year, backlogs, resume link, deadline, and publication status on every application.
4. Recruiters shortlist eligible applicants and schedule interviews. Transactions prevent overlapping interviews for the student and the scheduling interviewer.
5. After the interview stage, a recruiter can make an offer. The student can accept it.

```text
APPLIED → SHORTLISTED → INTERVIEW → OFFERED → ACCEPTED
   └──────── rejection / student withdrawal ──────┘
```

Application and interview lists currently return the latest 500 records. Opportunities have server-side search and pagination (12 per page). Dashboard statistics cover all visible records.

## Standard Docker setup

Docker Desktop or Docker Engine with Compose is required. This machine's verification uses native local services; Docker configuration is supplied for portability.

1. Copy `.env.example` to `.env`.
2. Set a randomly generated `JWT_SECRET` (at least 32 bytes), a database password, and initial `BOOTSTRAP_EMAIL` / `BOOTSTRAP_PASSWORD` (at least 12 characters).
3. Set `DEMO_ENABLED=true` only if you want local sample accounts.

```sh
docker compose up --build -d
```

Open **http://localhost:8080**. The same Spring Boot server serves the compiled React frontend and API. PostgreSQL and Redis stay on the private Compose network. Stop using `docker compose down`; do not use `-v` unless you intend to erase the database volume.

## Verification

```powershell
cd frontend
node scripts/run.mjs build
cd ../backend
mvn verify -Dcampusflow.redis.test=true
```

The Redis integration check expects Redis at `127.0.0.1:63799`. Without that service, run `mvn verify`; the explicitly opt-in Redis check is skipped. PostgreSQL tests create and tear down their own isolated real database. See [verification notes](docs/VERIFICATION.md) for the actually observed results.

The Node wrapper deliberately launches tool entrypoints without shell expansion so Windows paths containing `&` work. GitHub Actions runs the React build and backend tests with a Redis service.

To build one runnable JAR containing both frontend and backend, run `pwsh -File scripts/Build.ps1`. The result is `backend/target/campusflow-1.0.0.jar`; configure the database, Redis, and JWT environment variables before running it with `java -jar`.

## Deployment and portability

See [free deployment guide](docs/DEPLOYMENT.md), [API reference](docs/API.md), and [security notes](docs/SECURITY.md). `Dockerfile` and `render.yaml` package the original stack without a dependency on ChatGPT hosting. Source, schema migrations, and environment configuration remain in this repository. No cloud deployment has been performed; the current request is local verification first.

The unused `campusflow/` directory is an ignored scaffold from the earlier Sites exploration. It is not part of this application, Docker image, or build.
