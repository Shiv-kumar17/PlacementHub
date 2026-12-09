# PlacementHub — System Architecture

> Status: Draft v0.1 · Last updated: 2026-12-09

## 1. Architectural style

**Modular monolith**: one Spring Boot deployable, split into feature modules with explicit boundaries.

Why not microservices? One developer, one database, and no independent scaling needs yet. Microservices would add network failures, distributed transactions and deployment overhead without any benefit at this stage. The module boundaries are drawn so that a heavy module (for example email processing) *could* be extracted later.

**Rules for module boundaries** (checked by an ArchUnit test from Phase 1 onward):
1. A module exposes a `XxxFacade` (a public service interface) and DTOs. Other modules must not touch its repositories or entities.
2. Cross-module side effects use **Spring application events**. For example, `OpportunityRequirementsChanged` triggers eligibility recalculation without the opportunity module depending on the eligibility module.
3. External systems (Gmail, Gemini, Wikipedia) sit behind **port interfaces** in `integration/`, so tests can replace them with fakes.

## 2. Component diagram

```mermaid
flowchart LR
  subgraph Browser
    SPA["React + TS SPA<br/>(Vite, Tailwind, Router)"]
  end

  subgraph Backend["Spring Boot (modular monolith)"]
    direction TB
    SEC["Security<br/>session + CSRF + OAuth2 client"]
    subgraph Core["Feature modules"]
      AUTH[auth] --- PROF[profile]
      GMAIL[gmail] --> EMAIL[emailprocessing]
      EMAIL --> AIM[ai]
      EMAIL --> OPP[opportunity]
      OPP --> ELIG[eligibility]
      OPP --> COMP[company]
      COMP --> REV[review]
      COMP --> CAR[career]
      OPP --> LOC[location]
      ELIG --> REC[recommendation]
      CAR --> REC
      LOC --> REC
      REV --> REC
      PROF --> RES[resume]
      OPP --> APP[application]
      APP --> NOTI[notification]
      ANA[analytics]
    end
    SCHED["Scheduler + async executor"]
    PORTS["Integration ports"]
  end

  DB[(MySQL 8.4)]
  FILES[(Local / volume file storage<br/>resumes, attachments)]
  GOOGLE["Google OAuth + Gmail API"]
  GEMINI["Gemini API (opt-in)"]
  WIKI["Wikipedia / Wikidata APIs"]

  SPA -- "HTTPS JSON, session cookie, X-XSRF-TOKEN" --> SEC
  SEC --> Core
  SCHED --> GMAIL
  Core --> DB
  RES --> FILES
  EMAIL --> FILES
  PORTS --> GOOGLE
  PORTS --> GEMINI
  PORTS --> WIKI
```

## 3. The placement discovery pipeline (core flow)

```mermaid
sequenceDiagram
  autonumber
  participant S as Scheduler / "Sync now"
  participant G as GmailSyncService
  participant API as Gmail API
  participant P as EmailProcessingService
  participant AI as ExtractionProvider (Mock | Gemini)
  participant V as ExtractionValidator
  participant O as OpportunityService
  participant E as EligibilityEngine
  participant N as NotificationService

  S->>G: syncUser(userId)  [async, per-user lock]
  G->>G: decrypt refresh token, refresh access token if expired
  G->>API: history.list(startHistoryId) or messages.list(q)
  API-->>G: message IDs
  loop each new message ID (skip if already in source_emails)
    G->>API: messages.get(format=full)
    G->>P: RawEmail
    P->>P: rule pre-filter (sender, keywords) — irrelevant: store metadata only
    P->>P: parse HTML→text, PDF/XLSX attachments
    P->>AI: classify + extract (untrusted content in a delimited block)
    AI-->>P: JSON (schema v1)
    P->>V: validate and normalize — invalid fields become null + flag
    P->>O: upsertFromExtraction (dedupe / follow-up match)
    O-->>E: event OpportunityRequirementsChanged
    E->>E: evaluate rules → EligibilityResult
    E-->>N: event EligibilityComputed (newly eligible?)
    O-->>N: event OpportunityCreated / DeadlineChanged / Cancelled
  end
  G->>G: save new historyId + EmailSyncRun stats
```

**Idempotency points:**
- `source_emails` has a unique key on `(user_id, gmail_message_id)`, so processing the same message twice is a no-op.
- Opportunity matching uses `(user_id, company_id, normalized_role, drive_window)` together with the thread ID.
- Notifications have a unique key on `(user_id, dedupe_key)`.

## 4. Layering inside a module

```
controller   → HTTP only: binds and validates DTOs, calls the service, maps the result to a response DTO
service      → business logic, transactions, authorization checks (owner == current user)
repository   → Spring Data JPA interfaces; fetch joins / @EntityGraph to avoid N+1 queries
domain       → JPA entities + value objects + domain events
dto / mapper → request/response records; MapStruct mappers (see ADR-009)
validator    → domain validators (for example ExtractionValidator)
```

Controllers never return entities. That keeps the API safe from lazy-loading problems and stops sensitive fields leaking.

## 5. Recommended folder structure

```
PlacementHub/
├── README.md
├── AGENTS.md
├── .env.example
├── .gitignore
├── docker-compose.yml
├── docs/                         # PRD, ARCHITECTURE, DATABASE, API, SECURITY, ...
├── backend/
│   ├── pom.xml
│   ├── mvnw, mvnw.cmd, .mvn/      # Maven wrapper — no global Maven install needed
│   ├── Dockerfile
│   └── src/
│       ├── main/java/com/placementhub/
│       │   ├── PlacementHubApplication.java
│       │   ├── common/            # ApiError, exception handler, pagination, Clock, crypto util
│       │   ├── config/            # Security, CORS, async, scheduler, OpenAPI, Jackson
│       │   ├── auth/              # register/login/logout, Google sign-in, current user
│       │   ├── profile/           # student profile, skills, preferences
│       │   ├── gmail/             # OAuth connection, token store, sync orchestration
│       │   ├── emailprocessing/   # parsing, pre-filter, attachments, pipeline
│       │   ├── ai/                # AiProvider port, GeminiClient, MockProvider, prompts, schema
│       │   ├── opportunity/       # opportunities, requirements, rounds, corrections
│       │   ├── eligibility/       # rule engine + results
│       │   ├── company/           # companies, classifications, data sources
│       │   ├── review/            # employee reviews + summaries
│       │   ├── career/            # growth analysis
│       │   ├── location/          # cost of living, salary breakdown
│       │   ├── recommendation/    # weighted scoring + comparison
│       │   ├── resume/            # upload, parse, skill gap
│       │   ├── application/       # tracker, status suggestions
│       │   ├── notification/      # in-app notifications + preferences
│       │   ├── alumni/            # alumni profiles, interview experiences, moderation
│       │   └── analytics/         # read-only aggregate queries
│       │       (each module: controller/ service/ repository/ domain/ dto/ mapper/)
│       ├── main/resources/
│       │   ├── application.yml, application-dev.yml, application-test.yml
│       │   ├── db/migration/      # Flyway V1__init.sql, V2__..., R__seed_demo.sql
│       │   └── prompts/           # versioned prompt templates (extraction-v1.txt)
│       └── test/java/...          # unit, slice (@WebMvcTest/@DataJpaTest), integration (Testcontainers)
│       └── test/resources/emails/ # synthetic .eml fixtures
└── frontend/
    ├── package.json, vite.config.ts, tailwind config, tsconfig.json
    ├── Dockerfile, nginx.conf
    └── src/
        ├── main.tsx           # providers: TanStack Query, Theme, Toast, Router
        ├── index.css          # Tailwind v4 + brand theme tokens
        ├── api/               # client.ts (axios, CSRF), errors.ts (ApiError), types.ts, endpoints.ts, queries.ts (hooks)
        ├── routes/            # router.tsx, guards.tsx (RequireAuth, RequireProfile, RedirectIfSignedIn)
        ├── components/ui/     # Button, Field, Card, Badge, Skeleton, Spinner, Alert, EmptyState, Toast
        ├── components/layout/ # AppShell, Sidebar, navigation.ts, ThemeToggle, PageHeader
        ├── features/          # one folder per area: profile/ (forms) now; opportunities/, companies/... later
        ├── pages/             # route components (Landing, auth/, Onboarding, Dashboard, Profile, Settings)
        ├── theme/, lib/       # ThemeProvider; format (money, safe redirects), storage, debounce
        └── test/              # Vitest setup + render helpers
```

## 6. Runtime concerns

| Concern | Approach |
|---|---|
| **Async sync** | `@Async` on a bounded `ThreadPoolTaskExecutor` (core 4, queue 100). A per-user lock (DB row `gmail_connections.sync_locked_until`) stops two syncs for the same user overlapping. |
| **Scheduling** | `@Scheduled` every 5 minutes picks connections where `next_sync_at <= now()` (jittered). A cluster-safe lock (ShedLock) is added only if we run two instances. |
| **Caching** | Spring Cache abstraction. Company profiles are already cached in MySQL with a TTL, so there is **no Redis in the MVP**; Redis can be added later behind the same `@Cacheable` annotations (ADR-006). |
| **Retries** | Spring Retry (`@Retryable`, exponential backoff 1s→2s→4s, max 3) for Gmail and Gemini on 429/5xx/IO errors. 4xx errors other than 429 are not retried. |
| **AI failures** | The circuit is open, so emails are marked `PENDING_EXTRACTION` and re-queued by the scheduler. The UI shows "Extraction pending". |
| **Time** | Everything is stored in UTC (`DATETIME(6)` UTC). The UI shows times in the student's timezone (default Asia/Kolkata). A `Clock` bean is injected so tests are deterministic. |
| **Observability** | Logback JSON encoder, an MDC `requestId`/`userId` (an internal numeric ID, not the email address), a PII redaction converter, Actuator `/health` and `/info` only. |

## 7. Frontend architecture

- **Routing:** React Router (data router) with an authenticated `AppShell` layout route.
- **Server state:** **TanStack Query** (approved, ADR-021) over typed Axios endpoint functions. Query keys live in `api/queries.ts`; mutations update or invalidate the cache. Only transient errors (network, 5xx) are retried.
- **Forms:** plain controlled forms. The backend is the single source of validation rules; forms add native constraints for quick feedback and map `ApiError.fieldErrors` (from Problem Details) onto inputs with `aria-invalid`/`aria-describedby`. A form is remounted with `key={version}` to load fresh data, and sends `version` so a stale save gets 409 ("Load latest") instead of overwriting.
- **Guards are UX only:** hiding a route never protects data. The API enforces every rule. `?next=` redirects pass through `safeRedirectPath` (same-site paths only).
- **Honesty in the UI:** modules that aren't built are shown disabled with a "Soon" badge, and the dashboard shows only the student's real data plus empty states.
- **Theme:** Tailwind `dark:` class strategy, with the preference stored in `localStorage` and in the user settings.
- **Security:** no tokens in JS. Requests use cookies with `withCredentials`, and Axios reads the `XSRF-TOKEN` cookie automatically.

### Page map and navigation

```
Public:   /  (landing)   /login   /register   /privacy   /terms
Onboard:  /onboarding  (wizard: academics → skills → preferences; Gmail step added in Phase 2)
App shell (sidebar, collapsible):
  Dashboard           /app
  Opportunities       /app/opportunities           → /app/opportunities/:id
                                                       tabs: Overview · Eligibility · Source email · History
  Companies           /app/companies               → /app/companies/:id
                                                       tabs: Overview · Reviews · Career growth · Interview experiences
  Compare             /app/compare?ids=1,2,3
  Location & Salary   /app/location?opportunityId=
  Recommendations     /app/recommendations
  Resume & Skills     /app/resume
  Applications        /app/applications  (Kanban | List | Timeline)
  Alumni              /app/alumni  (browse + share experience)
  Notifications       /app/notifications
  Profile             /app/profile
  Settings            /app/settings/{account|gmail|notifications|preferences|privacy}
Admin:    /app/admin/{moderation|alumni-verification|demo-data}
```

Sidebar groups: **Discover** (Dashboard, Opportunities, Companies) · **Decide** (Recommendations, Compare, Location, Resume) · **Track** (Applications, Notifications) · **Community** (Alumni) · **Account**.

## 8. Deployment topology (target)

```mermaid
flowchart LR
  U[Student browser] -->|HTTPS| RP["Reverse proxy (Caddy/Nginx)<br/>TLS, gzip, security headers"]
  RP -->|/| FE[Frontend static build]
  RP -->|/api, /oauth2, /login| BE[Spring Boot container]
  BE --> DB[(MySQL container / managed DB)]
  BE --> VOL[(Encrypted volume: uploads)]
```

Serving the SPA and the API from **one origin** (a path-based proxy) keeps cookies first-party, removes most CORS complexity and keeps CSRF handling simple. In development, the Vite proxy (`/api → localhost:8080`) does the same job.
