# PlacementHub — Timeline, Checklist and Risks

> Legend: `[x]` done · `[ ]` pending · `[~]` in progress · `[!]` blocked (reason given)
> Last updated: 2026-12-09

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
- [~] Repo hygiene: `.gitignore` ✓, `.env.example` ✓, README skeleton ✓ — `.editorconfig`, branch `main` and first commit pending
- [x] Backend scaffold: Spring Boot 4.1.3, Maven wrapper, web, security, data-jpa, validation, flyway, mysql, actuator, oauth2-client, session-jdbc, springdoc 3.2.1, ULID, ArchUnit
- [x] `docker-compose.yml` (MySQL 8.4) + `application.yml` / `application-dev.yml` (reads `../.env`)
- [x] Flyway `V1__identity.sql`: users, audit_events, Spring Session tables — verified on MySQL 8.4 via Testcontainers
- [x] Flyway `V2__catalog_and_profile.sql` + repeatable `R__reference_data.sql` (22 branches, ~90 skills, ~65 aliases), verified on MySQL 8.4
- [x] Common: Problem Details exception handler, ULID public IDs, `Clock` bean, request-ID filter, in-memory rate limiter
- [ ] Common: JSON logging + PII redaction converter
- [x] Security config: server-side session, SPA CSRF cookie, security headers (CSP, frame deny, referrer), JSON 401/403, auth rate limit
- [x] Auth: register / login / logout / me + BCrypt(12) + password policy + 5-strike 15-min lockout + audit events
- [ ] Google sign-in (OAuth2 login) — needs a Google Cloud project (author)
- [x] Profile, certifications, skills, preferences, career-weights APIs + `catalog` module (branches, skill search) + validation + optimistic versions
- [ ] Publish a `StudentProfileChanged` event for eligibility recalculation (when the eligibility engine lands, Phase 2)
- [x] ArchUnit module-boundary test
- [ ] Frontend scaffold: Vite + React + TS + Tailwind + Router + Axios + Lucide + Recharts
- [ ] Design system primitives: Button, Input, Card, Badge, Skeleton, EmptyState, ErrorState, Toast, Modal
- [ ] AppShell: collapsible sidebar, topbar, dark mode, responsive nav
- [ ] Pages: Landing, Login, Register, Onboarding wizard, Profile, Settings (skeleton), Dashboard (placeholder data clearly labeled)
- [x] Tests (auth): 42 total, **all 42 passing** with MySQL (last run 2026-12-09)
- [x] Tests: cross-user isolation (profile, skills), CGPA/percentage bounds, invalid academic profiles — 95 total, all passing (2026-12-09)
- [ ] Docs: SETUP.md, TESTING.md, README update · Git tag `v0.1-foundation`

### Phase 2 — Core placement automation
- [ ] Synthetic email corpus (50 `.eml` files incl. edge cases) + expected JSON
- [ ] `V2` migrations: source_emails, attachments, extraction_runs, companies, opportunities, requirements...
- [ ] Ingestion via upload and paste → pipeline
- [ ] Normalizer (jsoup), attachment parsers (PDFBox, POI) with safety limits
- [ ] `AiProvider` port + `MockAiProvider` (rules) + extraction schema + validator + evidence check
- [ ] Opportunity matcher: dedupe, follow-ups, deadline change, cancellation
- [ ] Eligibility engine + results + recalculation events
- [ ] Opportunities list/detail UI + correction form + eligibility explanation
- [ ] Gmail OAuth connect/disconnect + token encryption + revocation
- [ ] Gmail sync (backfill, history, fallback), scheduler, per-user lock, retries, sync history UI
- [ ] `GeminiAiProvider` + `AiProcessingPolicy` gate + consent UI
- [ ] Extraction evaluation harness (report the measured accuracy)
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
