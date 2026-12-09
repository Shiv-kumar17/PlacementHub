# PlacementHub — Testing

> Last updated: 2026-12-09

## Running tests
```powershell
cd backend; .\mvnw.cmd test
```
Tests that need MySQL use **Testcontainers** and are **skipped automatically when Docker is not running**. They are reported as "Skipped", not as passing. Start Docker Desktop to run them.

## Test layers
| Layer | Tooling | What it proves | Example |
|---|---|---|---|
| Unit | JUnit 5, AssertJ, Mockito, `MutableClock` | Business rules, no Spring | `AuthServiceTest`, `PasswordPolicyTest`, `FixedWindowRateLimiterTest` |
| Web slice | `@WebMvcTest` + Spring Security test | HTTP contract: status codes, validation, CSRF, error format, headers, rate limits | `AuthControllerWebMvcTest` |
| Architecture | ArchUnit | Module boundaries (ARCHITECTURE.md §1) | `ArchitectureTest` |
| Integration | `@SpringBootTest` + Testcontainers MySQL 8.4 | Flyway migrations, Hibernate schema validation, full request flow | `PlacementHubApplicationTests`, `AuthFlowIntegrationTest` |
| E2E (Phase 6) | Playwright | User journeys in a browser | — |

## Latest recorded run
| Date | Command | Result |
|---|---|---|
| 2026-12-09 | `mvnw test` (JDK 24, no Docker) | 42 tests: 38 passed, 0 failed, 4 skipped (Docker-dependent) |
| 2026-12-09 | `mvnw test` (JDK 24, Docker Desktop 29.10.1) | 42 tests: 42 passed, 0 failed, 0 skipped |
| 2026-12-09 | `mvnw test`, after the profile slice | 95 tests: **95 passed, 0 failed, 0 skipped** |

The MySQL-backed tests verified the V1 migration and the entity-to-schema mapping against MySQL 8.4. They also caught two bugs that the mocked tests missed: a lock-wait deadlock between registration and the audit write, and a SESSION cookie missing HttpOnly/SameSite outside embedded-server mode. Both are fixed (see DECISIONS.md ADR-016 and ADR-017).

## Conventions
- Time-dependent logic takes an injected `Clock`; tests use `MutableClock`.
- Each web test that hits a rate-limited endpoint uses its own fake client IP, so tests stay independent.
- Spring Session keeps sessions in MySQL behind the `SESSION` cookie, so integration tests carry that cookie between requests (not `MockHttpSession`), just as a browser does.
- Known quirk: spring-security-test's `csrf()` post-processor wraps the shared CSRF repository once it has been used. A test that checks the real CSRF cookie therefore runs in a fresh context (`@DirtiesContext`).
- Every user-owned endpoint gets a cross-user test (user B requests user A's resource and must get 404) as soon as user-owned data exists (profile, from V2).

## Coverage checklist from the brief (status)
| Scenario | Status |
|---|---|
| Unauthorized access | ✅ 401 without a session, 403 without CSRF |
| Invalid input / validation | ✅ register body, password policy |
| Brute force | ✅ lockout + rate limit |
| Cross-user data leakage | ✅ profile and skills: one student cannot read or change another's (`/me` resources have no id in the URL) |
| CGPA boundary conditions, invalid academic profiles | ✅ CGPA 0.00/10.00/10.01/-0.01/3 decimals, percentage bounds, cross-field rules (⏳ eligibility comparisons in Phase 2) |
| Zero or invalid recommendation weights | ✅ all-zero gives 422, out of range gives 400 (⏳ scoring in Phase 4) |
| Email, AI, Gmail, resume, recommendation scenarios | ⏳ Phases 2–4 |
