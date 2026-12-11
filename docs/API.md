# PlacementHub — REST API Design

> Status: Draft v0.1 · Base path `/api/v1` · JSON · OpenAPI 3 via springdoc at `/swagger-ui` (dev profile only)
> Last updated: 2026-12-09

## 1. Conventions

| Topic | Convention |
|---|---|
| Auth | Session cookie (`SESSION`, HttpOnly, Secure, SameSite=Lax). State-changing requests need the `X-XSRF-TOKEN` header (double-submit from the `XSRF-TOKEN` cookie). |
| IDs | Public ULIDs (`"01JF3..."`) in URLs; internal numeric IDs are never exposed. |
| Ownership | Every `/me/...` and user resource is scoped to the current user. Requesting another user's resource returns **404** (not 403), so the API does not reveal whether it exists. |
| Pagination | `?page=0&size=20&sort=registrationDeadline,asc`, with `size` capped at 100. Response: `{ content, page, size, totalElements, totalPages }`. |
| Filtering | Explicit query params (`status`, `eligibility`, `employmentType`, `q`, `from`, `to`). No generic filter DSL, which avoids injection risk. |
| Dates | ISO-8601 UTC (`2026-12-09T10:15:00Z`). Plain dates use `YYYY-MM-DD`. |
| Money | `{ "amountPaise": 1200000000, "currency": "INR" }` plus a display helper on the frontend. |
| Unknown values | `null` together with `"unknownFields": [...]` where relevant. Missing data is never replaced with 0. |
| Errors | RFC 9457 Problem Details (see §3). |
| Versioning | URI version `/v1`; additive changes only within v1. |
| Rate limits | Auth endpoints: 10/min/IP. Sync now: 1 per 2 min per user. AI-backed endpoints: 20/hour per user. Exceeding a limit returns 429 with `Retry-After`. |

## 2. Status codes
`200` OK · `201` Created (with `Location`) · `202` Accepted (async sync job) · `204` No Content · `400` validation · `401` not authenticated · `403` authenticated but forbidden (role) · `404` not found / not yours · `409` conflict (duplicate, optimistic lock) · `413` file too large · `415` bad file type · `422` business rule violation (for example all weights zero) · `429` rate limited · `502/503` upstream (Gmail/AI) unavailable.

**Optimistic concurrency:** every editable resource returns a `version`. A PUT that sends back a `version` older than the stored one gets **409**, so two browser tabs cannot silently overwrite each other ("lost update"). If the PUT omits `version`, it simply overwrites.

## 3. Error format

`type` is a URN, `urn:placementhub:problem:<slug>`, with slugs `validation`, `unauthorized`, `forbidden`, `not-found`, `conflict`, `rate-limited`, `internal` and `http-<status>` for framework errors. We use a URN because we don't own a domain to host error pages on.

```json
{
  "type": "urn:placementhub:problem:validation",
  "title": "Validation failed",
  "status": 400,
  "detail": "One or more fields are invalid.",
  "instance": "/api/v1/me/profile",
  "requestId": "4f1c2a...",
  "errors": [ { "field": "cgpa", "message": "must be between 0.00 and 10.00" } ]
}
```
Stack traces, SQL and upstream error bodies are never returned.

## 4. Endpoints

### Auth
| Method | Path | Purpose |
|---|---|---|
| GET | `/auth/csrf` ✅ | Set the `XSRF-TOKEN` cookie → 204. Call on app start **and after login/logout/register** (they rotate the token). |
| POST | `/auth/register` ✅ | `{fullName, email, password}` → 201 + session (auto-login). 400 policy/validation, 409 email exists, 429 rate limited |
| POST | `/auth/login` ✅ | `{email, password}` → 200 + session. 401 with one generic message for wrong password, unknown email or locked account |
| POST | `/auth/logout` ✅ | Invalidate the session → 204 |
| GET | `/oauth2/authorization/google` | Start Google sign-in (Spring Security, outside `/api`) — *not yet implemented* |
| GET | `/auth/me` ✅ | `{id, email, fullName, role, emailVerified}`; onboarding state is added with profiles |

### Profile
| Method | Path | Purpose |
|---|---|---|
| GET / PUT | `/me/profile` ✅ | Academic profile. GET returns **404 until created**, which the frontend uses to show onboarding. PUT is a full replace (upsert); send back `version` to get 409 instead of overwriting a newer save |
| GET / PUT | `/me/certifications` ✅ | `{certifications:[{name, issuer?, issuedOn?, credentialUrl?}]}`, replace-all, at most 20; URLs must be http(s), dates not in the future |
| GET / PUT | `/me/skills` ✅ | `{skills:[{name, proficiency 1–5}]}`, replace-all, at most 100. Names may be aliases ("js", "k8s"); unknown or duplicate names give 400 with `skills[i].name` |
| GET / PUT | `/me/preferences` ✅ | `{preferredRoles[≤10], preferredLocations[≤10], expectedCtc: Money, careerGoals}`. GET returns empty lists and `version: null` before the first save |
| GET / PUT | `/me/career-weights` ✅ | Ten 0–10 weights plus `preferredCompanyTypes`. Defaults are all 5 (`customized: false`); all zeros gives **422** |
| GET | `/branches` ✅ | Branch list for dropdowns `[{code, name}]` |
| GET | `/skills?q=` ✅ | Skill autocomplete (names and aliases), at most 20 results; `%` and `_` are matched literally |
| GET | `/me/export` | Download all my data (JSON) |
| DELETE | `/me` | Delete the account (requires re-auth / password confirmation) → 202 |

### Gmail integration
| Method | Path | Purpose |
|---|---|---|
| GET | `/gmail/connection` | Status, google email, last sync, filters (**no tokens**) |
| POST | `/gmail/connect` | Returns the Google consent URL (state + PKCE stored in the session) |
| GET | `/gmail/oauth/callback` | OAuth redirect target → redirects to `/app/settings/gmail?connected=1` |
| DELETE | `/gmail/connection?purge=true` | Revoke + delete tokens (+ optionally purge emails) → 204 |
| PUT | `/gmail/connection/filters` | Sender allow-list, keywords, interval |
| POST | `/gmail/sync` | Trigger a manual sync → **202** `{ syncRunId }` |
| GET | `/gmail/sync-runs?page=` | Sync history |
| GET | `/gmail/sync-runs/{id}` | One run's status (polled by the UI) |

### Emails (ingestion and review)
| Method | Path | Purpose |
|---|---|---|
| POST | `/emails/upload` | multipart `.eml` (fallback path) → 202 |
| POST | `/emails/paste` | ✅ `{ subject?, sender?, body, sample? }` → **201** with the result (opportunities created or matched, validator findings); **200** if the same email was already added. 20/hour per student (ADR-022) |
| GET | `/emails?classification=&status=` | ✅ (no filters yet; latest 100) Processed emails list (metadata) |
| GET | `/emails/{id}` | ✅ (no attachments yet) Sanitized text body + attachments + extraction status |
| POST | `/emails/{id}/reprocess` | Re-run extraction (rate limited) |

### Opportunities and eligibility
| Method | Path | Purpose |
|---|---|---|
| GET | `/opportunities?status=&eligibility=&employmentType=&q=&deadlineFrom=&deadlineTo=&page=&sort=` | ✅ (no filters or paging yet; the UI filters) List; verdicts come from `GET /eligibility` (ADR-022) |
| GET | `/opportunities/{id}` | ✅ (no rounds/overrides yet) Full detail incl. requirements, evidence quotes, unknown fields, sources |
| PATCH | `/opportunities/{id}` | ✅ Student corrections: JSON Merge Patch (`application/merge-patch+json`) on 19 allowed fields + required `version` → updated detail with `overriddenFields`; 400 lists every invalid field; 409 if stale (ADR-024) |
| GET | `/opportunities/{id}/history` | ✅ Change events (deadline changes, cancellations, notices); also in the detail response as `history` |
| GET | `/opportunities/{id}/eligibility` | ✅ Verdict + per-rule results (PASS / FAIL / UNKNOWN / NOT_STATED) |
| GET | `/eligibility` | ✅ `[{ opportunityId, verdict }]` for all my opportunities |
| POST | `/eligibility/recalculate` | ✅ Force a recalculation for all my opportunities → 200 `{ evaluated }` (synchronous) |

### Companies, reviews, career growth
| Method | Path | Purpose |
|---|---|---|
| GET | `/companies?q=&category=&page=` | Search companies |
| GET | `/companies/{id}` | Profile + facts (with source URL and retrieval date) + classifications |
| POST | `/companies/{id}/refresh` | Re-fetch from sources (admin, or rate limited per user) |
| GET | `/companies/{id}/reviews?source=&aspect=&page=` | Reviews (each tagged with its source and `isDemo`) |
| GET | `/companies/{id}/reviews/summary` | Aspect averages, themes, count, date range, limitations |
| GET | `/opportunities/{id}/career-growth` | Advantages / disadvantages / skills / paths / risks + evidence refs + coverage |

### Location and salary
| Method | Path | Purpose |
|---|---|---|
| GET | `/locations?q=` | Cities with data |
| GET | `/locations/{id}` | Cost profile with source and as-of date |
| PUT | `/me/locations/{id}/expenses` | Save my expense overrides |
| GET | `/opportunities/{id}/salary-breakdown?locationId=` | CTC → fixed/variable → gross → est. in-hand → expenses → savings |

### Recommendations and comparison
| Method | Path | Purpose |
|---|---|---|
| GET | `/recommendations?page=` | Ranked opportunities with score, coverage, top factors |
| GET | `/opportunities/{id}/career-fit` | Factor-by-factor breakdown |
| POST | `/comparisons` | `{ opportunityIds: [2..4] }` → comparison table |
| POST | `/comparisons/summary` | AI trade-off summary for the same set (cached) |

### Resume
| Method | Path | Purpose |
|---|---|---|
| POST | `/me/resumes` | multipart PDF ≤ 5 MB → 201 |
| GET | `/me/resumes` | List (metadata) |
| GET | `/me/resumes/{id}/file` | Download own file (`Content-Disposition: attachment`) |
| DELETE | `/me/resumes/{id}` | Delete |
| POST | `/me/resumes/{id}/analyses` | `{ opportunityId? }` → skill match, gaps, roadmap |
| GET | `/me/resumes/{id}/analyses` | Past analyses |

### Applications
| Method | Path | Purpose |
|---|---|---|
| GET | `/applications?status=&view=board` | List or grouped board |
| POST | `/applications` | `{ opportunityId, status? }` → 201 (409 if it exists) |
| PATCH | `/applications/{id}` | `{ status, notes }` (with `version` for optimistic locking) |
| GET | `/applications/{id}/events` | Timeline |
| POST | `/applications/{id}/events` | Add an interview/OA event manually |
| GET | `/applications/suggestions` | Pending status suggestions from emails |
| POST | `/applications/suggestions/{id}/accept` · `/dismiss` | Act on a suggestion |

### Notifications
| Method | Path | Purpose |
|---|---|---|
| GET | `/notifications?unreadOnly=&page=` | List |
| GET | `/notifications/unread-count` | Badge count |
| POST | `/notifications/{id}/read` · `/notifications/read-all` | Mark read |
| GET / PUT | `/me/notification-preferences` | Per-type toggles |

### Alumni and moderation
| Method | Path | Purpose |
|---|---|---|
| POST | `/alumni/verification` | Start verification (college email OTP) |
| POST | `/alumni/verification/confirm` | Submit the OTP |
| GET | `/companies/{id}/experiences?page=` | Published experiences (anonymized) |
| POST | `/experiences` | Submit (→ PENDING) |
| PUT / DELETE | `/experiences/{id}` | Author edit / delete |
| POST | `/reports` | Report content |
| GET | `/admin/moderation?status=` | Queue (ADMIN) |
| POST | `/admin/moderation/{type}/{id}/decision` | Publish / reject / hide (ADMIN) |
| GET / POST | `/admin/alumni-verifications` | Manual verification (ADMIN) |

### Analytics
| Method | Path | Purpose |
|---|---|---|
| GET | `/analytics/summary?from=&to=` | KPI counts |
| GET | `/analytics/funnel?from=&to=` | Applications by status |
| GET | `/analytics/activity?from=&to=&bucket=week` | Time series (emails, opportunities, applications) |
| GET | `/analytics/skill-readiness` | Mandatory-skill coverage across eligible opportunities |

## 5. Example DTO — opportunity detail (abbreviated)

```json
{
  "id": "01JF3Q8K...",
  "company": { "id": "01JF2...", "name": "Nimbus Analytics", "categories": ["PRODUCT","STARTUP"], "isDemo": true },
  "title": "Software Engineer",
  "employmentType": "FULL_TIME",
  "compensation": { "ctc": {"amountPaise": 1200000000,"currency":"INR"}, "fixed": null, "variable": null, "stipendMonthly": null },
  "locations": ["Bengaluru"],
  "workMode": "HYBRID",
  "registrationDeadline": "2026-12-15T12:30:00Z",
  "requirements": {
    "minCgpa": 7.0, "minClass10Pct": 60.0, "minClass12Pct": 60.0,
    "eligibleBranches": ["CSE","IT","AIML"], "gradYears": [2027],
    "maxActiveBacklogs": 0, "maxHistoricalBacklogs": null,
    "mandatorySkills": ["Java","SQL"], "preferredSkills": ["Spring Boot"],
    "extraConditions": null
  },
  "eligibility": {
    "verdict": "UNCERTAIN",
    "rules": [
      { "rule": "MIN_CGPA", "outcome": "PASS", "reason": "Your CGPA 7.42 ≥ required 7.00" },
      { "rule": "HISTORICAL_BACKLOGS", "outcome": "UNKNOWN", "reason": "Email does not state a historical backlog policy" }
    ]
  },
  "unknownFields": ["fixed","variable","bondMonths","noticePeriodDays"],
  "sources": [ { "emailId": "01JF...", "relation": "CREATED", "receivedAt": "2026-12-08T05:10:00Z" } ],
  "overriddenFields": ["registrationDeadline"],
  "confidence": 0.82
}
```
