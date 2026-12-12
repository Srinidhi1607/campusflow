# API quick reference

All routes use `/api`. JSON bodies only. Protected routes require `Authorization: Bearer <JWT>`. Errors return a `message` where handled. Validation failures are 400; unauthenticated requests 401; role violations 403; inaccessible object lookups 404; uniqueness conflicts 409; excessive authentication attempts 429.

| Method / route | Access / purpose |
|---|---|
| GET `/config` | Public; demo-enabled flag |
| POST `/auth/register` | Public; `{name,email,password}`; student role only |
| POST `/auth/login` | Public; `{email,password}` → `{token,user}` |
| POST `/auth/logout` | Authenticated; revoke all user tokens |
| GET `/me` | Authenticated profile, without password hash |
| PUT `/me` | Student; `{name,department,cgpa,graduationYear,backlogs,skills,bio,resumeUrl}` |
| PUT `/me/password` | `{currentPassword,newPassword}`; revokes tokens |
| GET `/opportunities` | Search: `search`, `kind`, `mode`, `saved`, zero-based `page`; 12/page |
| POST `/opportunities` | Recruiter or officer; fields documented in `Requests.Opportunity` |
| PUT `/opportunities/{id}/status` | `{status,note}`; officer approval/rejection; owner/officer closure |
| PUT / DELETE `/opportunities/{id}/bookmark` | Student; save/unsave |
| POST `/opportunities/{id}/apply` | Student; `{coverNote}`; full eligibility checked |
| GET `/applications` | Scoped application list with profile snapshot and timeline; max 500 |
| PUT `/applications/{id}/status` | `{status,note}`; role-appropriate transitions only |
| POST `/applications/{id}/interviews` | Owner/officer; `{startsAt,endsAt,location,note}`; ISO timestamps with offset; 15–240 minutes |
| GET `/interviews` | Scoped agenda; max 500 |
| DELETE `/interviews/{id}` | Owner/officer cancellation, retained in history |
| GET `/dashboard` | User/role-specific totals; Redis cached for 30 seconds |
| GET / POST `/recruiters` | Officer; creation body `{name,email,password,company}` |

Health is `/actuator/health` (public, no internal details). In the combined Docker image `/` serves React. Client navigation uses local state rather than server-side paths.
