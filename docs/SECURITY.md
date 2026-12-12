# Security boundaries

## Implemented
- BCrypt at cost 12; passwords are never returned in user JSON.
- HS256 JWT issuer/signature/expiration validation. At least 32 secret bytes required at startup. One-hour expiration and database token-version checks on each authenticated request. Sign-out and password changes revoke all existing tokens for that user.
- JWT stored in browser sessionStorage so a tab reload can preserve sign-in. It is accessible to JavaScript; keep the frontend free of injected scripts. React escapes rendered text and the production backend sets a restrictive CSP. There is no cookie-based ambient authentication, so API CSRF protection is disabled intentionally.
- Public registration always creates a student. Recruiter creation requires an officer; the initial officer is provisioned through server environment configuration.
- Recruiters can access only their own postings and applications. Officers can access campus-wide data. The application represents a single institution, not multiple isolated tenants.
- Parameterized SQL, validated request DTOs, rejected unknown fields, server-side eligibility checks, database uniqueness, immutable application profile snapshots, transactional stage changes, and calendar conflict locks.
- HTTPS-only resume links. Resume contents are not uploaded, scanned, or fetched by the server. The link must be shareable with recruiters.
- Authentication throttling: 20 attempts per normalized email and 120 per network peer per 15 minutes, with bounded in-process state. This is single-instance throttling, not a distributed abuse protection service. Behind a proxy, peer-based quotas may be shared. Configure trusted-edge throttling before a large public launch.
- Redis contains per-user dashboard totals, not passwords or tokens. A failed cache read/write falls back to PostgreSQL. Cache TTL is 30 seconds. Live eligibility and authorization never use cached data.
- Application CSV export neutralizes leading spreadsheet formula characters.

## Operational responsibilities and limits
- Demo credentials and local development trust-authenticated PostgreSQL are intentionally local-only. Never expose the local launcher or enable demo data on the internet.
- Student academic details are self-reported in this version. Eligibility reflects those details, not a verified registrar feed. Officer verification, institutional SSO, email verification, and administrative account recovery are future work, not implemented claims.
- Interviews are scheduled for the acting recruiter/officer and the student. This does not model multi-interviewer panels or room booking.
- Calendar export and in-app updates work; email/SMS reminders and video conferencing infrastructure are not included.
- Free hosts do not promise uninterrupted availability. Configure database backups, provider TLS, secret rotation, and monitoring appropriate to any real deployment.
- This is a tested project build, not a claim of a completed independent penetration test or production certification.
