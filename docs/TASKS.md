# PlacementHub — Timeline, Checklist and Risks

> Legend: `[x]` done · `[ ]` pending · `[~]` in progress · `[!]` blocked (reason given)
> Last updated: 2026-12-11

## 1. Estimated timeline

Assumes about **15–20 hours per week** alongside coursework. Each phase ends with tests passing and a Git tag.

| Phase | Scope | Duration | Cumulative |
|---|---|---|---|
| 0 | Planning (this document set) | 1 week | wk 1 |
| 1 | Foundation: scaffolding, DB, auth, profile, app shell, basic dashboard | 3 weeks | wk 4 |
| 2 | Core automation: email ingestion (upload/paste first, then Gmail), extraction, opportunities, eligibility | 4–5 weeks | wk 9 |
| 3 | Company intelligence, reviews, career growth, location | 3 weeks | wk 12 |
| 4 | Recommendations, comparison, resume and skill gap | 3 weeks | wk 15 |
| 5 | Tracker, notifications, alumni, analytics, (calendar) | 3 weeks | wk 18 |
| 6 | Hardening, E2E tests, Docker, deployment, README, demo video | 2 weeks | wk 20 |

**Placement-season tip:** if you need something demo-able sooner, the MVP (end of Phase 2 plus a thin tracker) is reachable around **week 10**.

## 2. Phase checklist

### Phase 0 — Planning
- [x] Inspect workspace (empty repo, no commits)
- [x] PRD, MVP, FR/NFR — `docs/PRD.md`
- [x] Architecture, component and sequence diagrams, folder structure — `docs/ARCHITECTURE.md`
- [x] Database schema and ER diagrams — `docs/DATABASE.md`
- [x] REST API design — `docs/API.md`
- [x] Security and privacy architecture — `docs/SECURITY.md`
- [x] Gmail/AI strategy and data availability — `docs/INTEGRATIONS.md`
- [x] Decisions and stack issues — `docs/DECISIONS.md`
- [x] **Author approval of the plan** (2026-12-09; ADR-009 libraries treated as approved)
- [ ] Resolve open questions (PRD §10) and ADR-010 (frontend libraries)

### Phase 1 — Foundation
- [!] Install JDK 21 LTS — *author*. Builds currently work on the installed JDK 24 (compiles to Java 21 bytecode via `--release 21`), but 21 LTS is the supported target.
- [x] Docker Desktop — already installed (per-user, 29.10.1). The MySQL-backed tests now run.
- [x] Repo hygiene: `.gitignore`, `.env.example`, README, `.editorconfig`, branch `main` with commits
- [x] Backend scaffold: Spring Boot 4.1.3, Maven wrapper, web, security, data-jpa, validation, flyway, mysql, actuator, oauth2-client, session-jdbc, springdoc 3.2.1, ULID, ArchUnit
- [x] `docker-compose.yml` (MySQL 8.4) + `application.yml` / `application-dev.yml` (reads `../.env`)
- [x] Flyway `V1__identity.sql`: users, audit_events, Spring Session tables — verified on MySQL 8.4 via Testcontainers
- [x] Flyway `V2__catalog_and_profile.sql` + repeatable `R__reference_data.sql` (22 branches, ~90 skills, ~65 aliases), verified on MySQL 8.4
- [x] Common: Problem Details exception handler, ULID public IDs, `Clock` bean, request-ID filter, in-memory rate limiter
- [x] Common: logging with PII redaction (`common/logging`): readable redacted logs in `dev`, one-line JSON everywhere else (`logback-spring.xml`, no new dependency); MDC `requestId` + internal `userId`; 6 unit tests; JSON mode checked on a real start-up
- [x] Security config: server-side session, SPA CSRF cookie, security headers (CSP, frame deny, referrer), JSON 401/403, auth rate limit
- [x] Auth: register / login / logout / me + BCrypt(12) + password policy + 5-strike 15-min lockout + audit events
- [!] Google sign-in (OAuth2 login) — **blocked**: needs a Google Cloud project and OAuth client from the author. Email/password sign-in is complete. Can also move to Phase 2 alongside the Gmail connection, which needs the same project
- [x] Profile, certifications, skills, preferences, career-weights APIs + `catalog` module (branches, skill search) + validation + optimistic versions
- [ ] Publish a `StudentProfileChanged` event for eligibility recalculation (when the eligibility engine lands, Phase 2)
- [x] ArchUnit module-boundary test
- [x] Frontend scaffold: Vite 8 + React 19 + TS 6 + Tailwind 4 + React Router 7 + TanStack Query 5 + Axios + Lucide + Recharts (installed, first chart in Phase 5) — ADR-021
- [x] API client: same-origin `/api` proxy, CSRF cookie→header with one retry on 403, Problem Details → `ApiError` with per-field errors
- [x] Design system primitives: Button, TextField/SelectField/TextAreaField, Card, Badge, Skeleton, Spinner, Alert (used as the error state), EmptyState, Toast
- [ ] Modal/dialog primitive — not needed yet; add with the first confirm-delete flow
- [x] AppShell: collapsible sidebar (remembered), mobile drawer (Esc closes), topbar, light/dark/system theme, skip link; unbuilt modules shown disabled with "Soon"
- [x] Pages: Landing (honest per-feature status), Login, Register, Onboarding wizard (academics → skills → preferences), Profile (4 tabs), Settings, Dashboard (real profile data + empty states, no placeholder numbers), 404
- [x] Route guards: RequireAuth (`?next=` with open-redirect protection), RequireProfile → onboarding, RedirectIfSignedIn
- [x] Session-expiry handling: any 401 marks the user signed out, so the guard redirects to login and keeps the page (found in the Phase 1 review; test + browser check)
- [x] Frontend tests: 29 Vitest tests (28 earlier +1 session expiry) (client CSRF/retry/errors, guards, login errors, profile form field errors + 409, money/redirect helpers, theme), all passing; lint, typecheck and production build clean (2026-12-09)
- [x] Verified in a browser against the real backend + MySQL: register → onboarding (server validation shown inline) → dashboard → priorities save → sign out → sign in back to the requested page; mobile layout and dark/light (2026-12-09)
- [ ] Production CSP: add a hash for the inline theme script in `index.html` when the deployment config is written
- [x] Tests (auth): 42 total, **all 42 passing** with MySQL (last run 2026-12-09)
- [x] Tests: cross-user isolation (profile, skills), CGPA/percentage bounds, invalid academic profiles — 95 total, all passing (2026-12-09)
- [x] Docs: SETUP.md, TESTING.md (incl. the **Phase 1 manual verification checklist**), README updated for the frontend
- [x] Phase 1 checks (2026-12-09): backend `mvnw verify` **101/101 passed** (MySQL via Testcontainers); frontend 29/29 passed, lint 0 problems, typecheck and build clean
- [x] **Author sign-off**: the author asked to continue to Phase 2 (2026-12-10)
- [ ] Git tag `v0.1-foundation` (after Google sign-in and log redaction)

### Phase 2 — Core placement automation
- [x] Synthetic email corpus: **50 fictional emails** with expected JSON and labelling rules (`src/test/resources/emails/README.md`), split 35 tuning / 15 held-out
- [x] `V3` migration: source_emails, extraction_runs, companies, opportunities + requirements/branches/years/skills/evidence/sources, eligibility_results (attachments, rounds, overrides: later)
- [x] Ingestion via **paste** → pipeline (normalize → content-hash de-dupe → extract → validate → opportunities → eligibility), 20/hour per student, fictional sample flagged as demo
- [ ] Ingestion via `.eml` upload (needs a MIME parser: ADR first)
- [x] Normalizer (jsoup): HTML → line-structured text, hidden text/scripts removed, links kept visible, invisible Unicode and quoted replies dropped
- [ ] Attachment parsers (PDFBox, POI) with safety limits
- [x] `AiProvider` port + `MockAiProvider` (rules, `mock-rules-v1`) + extraction schema v1 (+ stipend, class 10/12, history, extra conditions) + validator with evidence and number-in-quote checks + `extraction_runs` audit
- [x] Opportunity matcher: duplicates (same email = no-op; same company + role + month = linked as DUPLICATE) and **follow-ups**: deadline changes and cancellations applied to exactly one matching opportunity as recorded change events (V4 `opportunity_events`); shortlist/test/interview/result emails linked as updates; ambiguous or unmatched follow-ups change nothing (ADR-023). Browser-checked 2026-12-11
- [ ] Follow-up matching by Gmail thread id (with Gmail sync)
- [x] Eligibility engine (pure Java, inclusive 2-decimal comparisons, PASS/FAIL/UNKNOWN/NOT_STATED, ADR-022) + stored results + recalculation on profile, skills and requirement events
- [x] UI: Add email page (paste + fictional sample), Opportunities list (verdict filter, deadlines), detail page (explained verdict, requirements with "from the email" quotes, not-mentioned list, confirm before opening links), dashboard overview
- [x] Correction form (FR-3.5): `PATCH /opportunities/{id}` JSON Merge Patch on 19 allowed fields, all validated, `version` required; changes stored in `opportunity_field_overrides` (V5) and shown as "Edited by you"; corrected deadline/status are never overwritten by later emails; eligibility recalculated (ADR-024). Browser-checked 2026-12-11
- [ ] Correcting the company of an opportunity; "reset to the email's value"
- [x] Full `mvnw verify`: **151 passed, 0 failed, 0 skipped** (2026-12-11). V3 applied to the dev database. Browser check: sample email → "Found 1 new opportunity" → detail page with explained verdict, evidence quotes, demo badge and link confirmation → profile change recalculated the verdict live (Not eligible → Check details)
- [ ] Gmail OAuth connect/disconnect + token encryption + revocation
- [ ] Gmail sync (backfill, history, fallback), scheduler, per-user lock, retries, sync history UI
- [ ] `GeminiAiProvider` + `AiProcessingPolicy` gate + consent UI
- [x] Extraction evaluation harness (`ExtractionEvaluationTest`): per-field precision/recall/F1 + category accuracy per split, with regression floors. Measured 2026-12-11 (rules v2): tuning F1 100%, held-out F1 97% (docs/EVALUATION.md, incl. limits)
- [ ] Tests from the PRD/brief list: missing info, duplicates, multi-company email, bad AI data, deadline change, cancellation, expired token, failed API, CGPA boundaries, unknown requirements, prompt injection
- [ ] Tag `v0.2-core`

### Phase 3 — Company intelligence
- [ ] Company facts from Wikipedia/Wikidata with attribution, TTL cache, alias table
- [ ] Classification (provenance), company page UI
- [ ] Reviews: alumni + demo sources, aspect ratings, summaries (AI) with counts and limitations
- [ ] Career growth analysis (rules + grounded narrative + coverage)
- [ ] Location dataset + salary breakdown calculator + expense overrides
- [ ] Tag `v0.3-intel`

### Phase 4 — Decision support
- [ ] Weighted Career Fit engine + coverage + explanations (tests: zero/invalid weights, missing factors)
- [ ] Recommendations page
- [ ] Comparison table + AI trade-off summary (tests: incomplete data)
- [ ] Resume upload (secure) + parsing + skill extraction + matching + roadmap (tests: invalid uploads)
- [ ] Tag `v0.4-decide`

### Phase 5 — Advanced
- [ ] Application tracker (Kanban + timeline), suggestions from emails
- [ ] Notifications + preferences + dedupe + deadline reminder job
- [ ] Alumni verification, experiences, moderation, reports, admin pages
- [ ] Analytics endpoints + dashboard charts with date ranges
- [ ] (Optional) Email notifications, Google Calendar
- [ ] Tag `v0.5-advanced`

### Phase 6 — Testing and deployment
- [ ] Testcontainers MySQL integration suite; coverage report (JaCoCo)
- [ ] Playwright E2E: onboarding → upload email → opportunity → eligibility → track
- [ ] Security pass: dependency scan (OWASP dependency-check / `npm audit`), ZAP baseline scan, gitleaks
- [ ] Performance: query counts, indexes, bundle size
- [ ] Dockerfiles + compose (prod profile) + reverse proxy
- [ ] Deploy (see ADR-007), DEPLOYMENT.md, README screenshots, demo video
- [ ] Tag `v1.0`

## 3. Technical challenges and alternatives

| # | Challenge | Impact | Primary approach | Alternative / fallback |
|---|---|---|---|---|
| 1 | Gmail restricted-scope verification (CASA) | Cannot go public with Gmail | Testing mode, ≤100 test users | `.eml` upload / paste; synthetic inbox for demos |
| 2 | 7-day refresh-token expiry in Testing | Weekly reconnect | `REAUTH_REQUIRED` + notification | Verified app (future) |
| 3 | College Workspace blocks third-party apps | Gmail connect fails | Detect the error and show a clear message | Upload/paste; personal forwarding (with caution) |
| 4 | AI hallucination | Wrong eligibility | Evidence quotes + validator + student review | Rule-based extractor only |
| 5 | Gmail data to Gemini free tier violates Limited Use | Policy breach | `AiProcessingPolicy` gate: mock by default | Paid tier + consent; local LLM (Ollama) |
| 6 | Free-tier AI rate limits | Slow extraction | Queue + backoff + caching | Mock provider |
| 7 | Inconsistent email formats (tables, images, scanned PDFs) | Missed fields | Attachment parsing + "needs review" status | OCR (Tesseract) as a future enhancement |
| 8 | Company name ambiguity ("TCS" vs "Tata Consultancy Services") | Duplicate companies | Normalization + alias table + domain match | Admin merge tool |
| 9 | No review/salary APIs | Thin review data | Alumni reviews + labeled demo data | Licensed provider (future) |
| 10 | Follow-up matching errors | Duplicate or merged opportunities | Thread ID + (company, role, window) key + confidence | Student "merge / split" action |
| 11 | Timezones in deadlines ("5 PM") | Off-by-hours deadlines | Assume the college timezone (IST), flag `deadlineTimezoneStated=false` | Student correction |
| 12 | Scope size (15 modules) | Unfinished project | Strict MVP; phase gates | Drop Calendar/alumni if time runs out |
