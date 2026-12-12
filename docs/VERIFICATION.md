# Verification record — 2026-09-24

## Automated checks observed

- React/TypeScript production build: passed (`node frontend/scripts/run.mjs build`).
- Spring Boot compilation and executable JAR packaging: passed (`mvn -q -DskipTests package`).
- Full backend integration suite: **14 tests, 0 failures, 0 errors, 0 skipped** (`mvn -q verify -Dcampusflow.redis.test=true`).
- Tests used real PostgreSQL **14.22**, isolated from the persistent demo database. No H2 database or fake persistence was used.
- Redis **7.4.7** answered `PING` with `PONG`; the integration suite verified cached dashboard values, user/role isolation, and a bounded 30-second expiry.
- Executable JAR contains the compiled React HTML/CSS/JavaScript in `BOOT-INF/classes/static`.
- Started the packaged JAR on an isolated verification port: health returned `UP`, `/` returned HTTP 200 with the React root, same-origin student login succeeded, and live dashboard data returned three applications and six opportunities. Stopped this extra verification process afterward.
- npm dependency installation reported zero audit vulnerabilities at install time. This is not a complete independent security audit.

The suite exercises student-only registration, invalid credentials, elevated-role rejection, token tampering/expiry/logout revocation, password-change revocation, allowed/denied origins, pending-post visibility, recruiter ownership, every academic eligibility rule, duplicate and concurrent application submission, profile snapshots, stage restrictions, interview duration/conflicts/cancellation, offer acceptance, filtering, bookmarks, input validation, and real Redis caching.

## Browser checks observed

- Student demo sign-in; dashboard loaded six opportunities, two initial applications, one interview, and the profile completeness indicator.
- Submitted a sample Arcway application through the browser. A success message appeared and the live application count increased to three. This sample remains in the local database.
- Searched `Northstar`; the result list reduced to one opportunity.
- Inspected desktop layout at 1440 × 1000 and mobile opportunity layout at 390 × 844; no visible horizontal clipping was found in those checked views.
- Recruiter demo sign-in; only the recruiter's own opportunity/application appeared. The application detail showed the saved profile, timeline, and appropriate actions.
- Officer demo sign-in; campus-wide application totals and recruiter management were visible.
- Browser console error/warning inspection returned an empty list after these checks.
- Found and fixed a localhost CORS mismatch during browser testing; added a regression test for both localhost spellings and an untrusted origin.
- Restored the browser's normal viewport after breakpoint checks.

## Local lifecycle

- `Start-Local.ps1 -SkipBuild` started the application and reported ready only after UI and backend health checks succeeded.
- `Stop-Local.ps1` stopped its recorded Redis, backend and frontend, shut down the embedded PostgreSQL instance, and retained database files.
- Restart succeeded and preserved the demo data.
- All runtime data and secrets remain in ignored `.local/`; no cloud accounts, paid resources, or public deployment were created.

## Not claimed

- Docker images/Compose were not executed because Docker is not installed here. Configuration is included; equivalent Java and native database processes were tested.
- GitHub Actions was authored but not run on GitHub.
- No production deployment, load test, independent penetration test, registrar integration, SMTP/SMS delivery, or uptime guarantee.
- Mobile inspection covers the checked screens and dimensions, not every device/browser combination.
- Email/SMS reminders, resume-file uploads, institutional SSO, and self-service account recovery are not implemented.
