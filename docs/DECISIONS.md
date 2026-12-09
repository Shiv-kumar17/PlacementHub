# PlacementHub — Architecture Decision Records

> Format: Context → Decision → Consequences. Status: **Proposed** until the author approves.
> Last updated: 2026-12-09

## Stack compatibility review (findings)

| Item in brief | Finding | Recommendation |
|---|---|---|
| Java 21 | The machine has **JDK 24** (non-LTS, already out of support). Maven is not installed. | Install **Temurin JDK 21 LTS**. Use the **Maven wrapper** (`mvnw`), so no global Maven is needed. |
| Spring Boot version | As of Dec 2026 the **Spring Boot 4.x** line is the supported OSS line; 3.5.x OSS support has ended. Boot 4 brings Jakarta EE 11, Hibernate 7, Jackson 3 and modular starters (e.g. `spring-boot-starter-flyway`). | **Resolved:** Spring Boot 4.1.3 + springdoc 3.2.1 (ADR-013) |
| MySQL | No local MySQL or Docker found | **MySQL 8.4 LTS** via Docker Compose (preferred), or a native install |
| Redis | Not needed for the MVP; caching is per-entity with DB TTL and the rate limiter is in-memory | **Defer**; add behind Spring Cache if we scale out (ADR-006) |
| JWT "or" sessions | Both are listed | **Sessions** (ADR-003) |
| Gemini as "initial AI provider" with Gmail data | Free tier conflicts with Google Limited Use for Gmail data | Mock is the default; Gemini only behind the policy gate (ADR-005) |
| Glassdoor / LinkedIn / AmbitionBox / Indeed reviews | No permitted APIs | Alumni + labeled demo data + outbound links |
| Cost-of-living APIs | Numbeo is paid | Curated dataset + manual input |
| Gmail for all users | Restricted scope → CASA | Testing mode + upload fallback (ADR-007) |
| HTML email → text | Not in the stack | Add **jsoup** (ADR-009) |
| Frontend server state | Plain Axios scales poorly to 18 pages | Propose **TanStack Query** (ADR-010) |

---

### ADR-001 — Modular monolith
**Context:** one developer, one DB, 15 feature areas. **Decision:** a single Spring Boot app with a package per module, facades plus events between modules, and an ArchUnit test enforcing the boundaries. **Consequences:** simple deployment and transactions; modules can be extracted later.

### ADR-002 — Opportunities are per user; companies are global
**Context:** opportunities come from private inboxes. **Decision:** `opportunities.user_id` is NOT NULL; companies are shared. **Consequences:** some duplicate extraction work across students (mitigated by caching by content hash for each user); no privacy leakage.

### ADR-003 — Server-side session auth over JWT
**Context:** the SPA and API are on one origin, and the OAuth tokens must stay on the server. **Decision:** Spring Session JDBC with HttpOnly cookies and CSRF tokens. **Consequences:** instant revocation and no tokens in JS; needs CSRF handling (built into Spring Security); scaling out requires sticky sessions or the shared DB, which we already have.

### ADR-004 — Email/password plus Google sign-in; Gmail as separate consent
**Context:** Gmail scope verification may fail or be blocked. **Decision:** login never depends on Gmail; Gmail is incremental authorization. **Consequences:** the app is usable even when Gmail is unavailable.

### ADR-005 — Pluggable AI with a policy gate
**Decision:** an `AiProvider` interface; Mock is the default; Gemini is used for real Gmail data only when `GEMINI_PAID_TIER=true` and the user has consented. **Consequences:** ₹0 development, honest compliance story, deterministic tests.

### ADR-006 — No Redis in the MVP
**Decision:** use the Spring Cache abstraction with an in-memory map, and keep the company cache in MySQL. **Consequences:** fewer moving parts; revisit if we run more than one instance.

### ADR-007 — Gmail in Testing mode; upload fallback first-class
**Decision:** build `.eml` upload/paste ingestion **before** Gmail so the pipeline can be demoed with no Google dependency. **Open:** deployment target (local Docker plus video, or a free-tier host such as Render/Railway/Fly plus a managed MySQL). Free tiers change often, so this is decided in Phase 6.

### ADR-008 — Gemini via Spring RestClient, not an SDK
**Decision:** a thin REST client for `generateContent`. **Consequences:** easy to mock with MockRestServiceServer; we maintain the request DTOs ourselves.

### ADR-009 — Additional small libraries (needs approval)
| Library | Why | Alternative |
|---|---|---|
| **jsoup** | Safe HTML → text for emails | Regex stripping (unsafe, buggy) |
| **MapStruct** | Compile-time DTO mappers; no reflection | Hand-written mappers (fine too, more code) |
| **ULID creator** (tiny) | Non-enumerable public IDs | UUIDv7 via `java.util.UUID` plus a custom generator |
| **Testcontainers** | Real MySQL in integration tests | H2 (dialect mismatch; not recommended) |
| **ArchUnit** | Enforce module boundaries | Code review only |
| **Spring Retry** | Declarative backoff | Hand-written retry loop |

### ADR-010 — Frontend additions (needs approval)
**Proposal:** **TanStack Query** (server cache, retries, pagination) and optionally **React Hook Form + Zod** (accessible forms with typed validation). These are widely used and make interview explanations easier. Without them we write our own hooks.

### ADR-011 — Money in paise (BIGINT), CGPA in DECIMAL
Avoids floating-point errors; CGPA boundary comparisons are exact (`7.00 >= 7.00`).

### ADR-013 — Pinned backend versions (2026-12-09)
**Decision:** Spring Boot **4.1.3**, not 4.2.0. 4.2.0 was the newest release when the project was scaffolded, but it was very recent; 4.1.x is a supported line with a settled ecosystem. springdoc-openapi 3.2.1, ulid-creator 5.2.4, ArchUnit 1.5.1, MySQL 8.4 image. **Consequences:** move to 4.2.x after Phase 2 once libraries confirm support.

### ADR-014 — JSON login endpoint instead of Spring form login
**Context:** the SPA sends JSON; form login redirects and expects form-encoded bodies. **Decision:** `POST /api/v1/auth/login` is a normal controller that calls the `AuthenticationManager`. Then `SessionAuthenticator` does what the form-login filter would: rotate the session ID (session fixation), rotate the CSRF token, and save the security context in the session. **Consequences:** errors use the same Problem Details format as the rest of the API, and lockout logic is plain, unit-testable Java.

### ADR-015 — `full_name` lives on `users`
Registration needs a name before any profile exists, and the name is identity data. The `student_profiles` table (V2) will not duplicate it.

### ADR-016 — Audit writes join the caller's transaction (2026-12-09)
**Context:** `AuditService.record` used `REQUIRES_NEW`. During registration, the new transaction's foreign-key check waited on the caller's uncommitted `users` row while the caller waited for the audit call: a self-deadlock, ending in a lock-wait timeout (HTTP 500). Mocked tests could not catch it; the MySQL integration test did. **Decision:** use `REQUIRED`. **Consequences:** no deadlock; an audit row is kept only if the action it describes commits. Failed-login audits still persist because `login()` itself is not transactional.

### ADR-017 — SESSION cookie attributes set in code (2026-12-09)
**Context:** Spring Boot 4 applies `server.servlet.session.cookie.*` only when running with an embedded server. In a WAR deployment or MockMvc test it copies the servlet container's defaults, and a test showed `SESSION` being sent **without HttpOnly or SameSite**. **Decision:** a `CookieSerializer` bean (`SessionCookieConfig`) fixes HttpOnly, SameSite=Lax and Path, with Secure driven by config. **Consequences:** cookie security no longer depends on how the app is deployed, and the integration test asserts it.

### ADR-018 — `catalog` module; modules reference each other by id (2026-12-09)
**Context:** branches and skills are shared reference data. Profiles use them now, and opportunity requirements will use the same dictionary in Phase 2, so that matching works. **Decision:** a separate `catalog` module owns them behind `CatalogService`. Other modules store only ids or codes (`student_skills.skill_id`, `student_profiles.branch_code`) with **no JPA association** across modules, and look names up in one batch call (`findSkillsByIds`). Database foreign keys still enforce integrity. **Consequences:** modules stay decoupled (ArchUnit-checked) and there is no hidden lazy loading across modules. Students must pick skills from the dictionary; free-text skills are rejected because they could never match company requirements. Missing skills are added to `R__reference_data.sql`.

### ADR-019 — Lists as collection tables, not JSON columns (2026-12-09)
Preferred roles, locations and company types are stored as one row per item (`@ElementCollection`), not as a JSON column. This keeps the schema normalized, lets the database enforce uniqueness and allowed values, and avoids depending on Hibernate's JSON support, which ties into Jackson versions. Duplicates differing only in case are merged in code first, because the MySQL collation is case-insensitive.

### ADR-020 — Optimistic concurrency with client-supplied `version` (2026-12-09)
Editable resources return a `version` (JPA `@Version`). A PUT may send it back; if the stored version is newer the API answers **409** instead of silently overwriting (two-tab "lost update"). A `version` of `null` on the entity means "not saved yet", which also lets Spring Data persist rows whose id we assign ourselves (the user id) without a needless SELECT. Concurrent writes that slip past this check are caught by Hibernate's version check and also mapped to 409.

### ADR-021 — Frontend stack and pinned versions (2026-12-09)
**ADR-010 resolved:** the author approved **TanStack Query** for server state. React Hook Form and Zod are *not* added; forms are small controlled components that map server Problem Details field errors onto inputs, so validation rules live in one place (the backend).
**Pinned versions** (exact, each at least two weeks old when chosen): Vite 8.3.8, React 19.3.1, TypeScript **6.0.3**, React Router **7.18.7**, TanStack Query 5.108.4, Axios 1.21.1, Tailwind CSS 4.3.5, Lucide 1.80.0, Recharts 3.11.1. Testing: Vitest 5.1.2, Testing Library, jsdom. Lint: ESLint 10 with typescript-eslint.
- **Not TypeScript 7:** typescript-eslint 8.74 supports TypeScript below 6.1 only.
- **Not React Router 8:** it requires Node ≥ 22.22; the dev machine has 22.17. 7.x has the same data-router API.
**Dev setup:** the Vite dev server proxies `/api` to Spring Boot, so the browser sees one origin, the same as production (ARCHITECTURE.md §8). Cookies stay first-party and no CORS configuration is needed.

### ADR-012 — Evidence-quoted extraction
The model must return a supporting quote for every extracted field, and the validator rejects quotes that do not appear in the source. This is the main anti-hallucination mechanism.
