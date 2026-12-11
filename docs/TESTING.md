# PlacementHub — Testing

> Last updated: 2026-12-09

## Running tests
```powershell
cd backend; .\mvnw.cmd test
```
Tests that need MySQL use **Testcontainers** and are **skipped automatically when Docker is not running**. They are reported as "Skipped", not as passing. Start Docker Desktop to run them.

Frontend (no backend or Docker needed: the API layer is mocked):
```powershell
cd frontend; npm test; npm run lint; npm run build
```

## Test layers
| Layer | Tooling | What it proves | Example |
|---|---|---|---|
| Unit | JUnit 5, AssertJ, Mockito, `MutableClock` | Business rules, no Spring | `AuthServiceTest`, `PasswordPolicyTest`, `FixedWindowRateLimiterTest`, `LogRedactorTest` |
| Web slice | `@WebMvcTest` + Spring Security test | HTTP contract: status codes, validation, CSRF, error format, headers, rate limits | `AuthControllerWebMvcTest` |
| Architecture | ArchUnit | Module boundaries (ARCHITECTURE.md §1) | `ArchitectureTest` |
| Integration | `@SpringBootTest` + Testcontainers MySQL 8.4 | Flyway migrations, Hibernate schema validation, full request flow | `PlacementHubApplicationTests`, `AuthFlowIntegrationTest` |
| Extraction evaluation | 50 labelled fictional emails (35 tuning / 15 held-out) | Field precision/recall/F1 and category accuracy; fails below regression floors | `ExtractionEvaluationTest` → docs/EVALUATION.md |
| Extraction | Synthetic fictional emails in `src/test/resources/emails` + fabricated "model output" | The reader finds stated facts and nothing else; the validator drops values without a real quote, numbers not in their quote, out-of-range values and non-http links | `ExtractionPipelineTest`, `ExtractionValidatorTest` |
| Frontend unit/component | Vitest + jsdom + Testing Library + user-event | API client (CSRF fetch, 403 retry, Problem Details → field errors), route guards, forms showing server errors on the right inputs, helpers | `client.test.ts`, `guards.test.tsx`, `ProfileForm.test.tsx` |
| E2E (Phase 6) | Playwright | User journeys in a browser | — |

## Latest recorded run
| Date | Command | Result |
|---|---|---|
| 2026-12-09 | `mvnw test` (JDK 24, no Docker) | 42 tests: 38 passed, 0 failed, 4 skipped (Docker-dependent) |
| 2026-12-09 | `mvnw test` (JDK 24, Docker Desktop 29.10.1) | 42 tests: 42 passed, 0 failed, 0 skipped |
| 2026-12-09 | `mvnw test`, after the profile slice | 95 tests: **95 passed, 0 failed, 0 skipped** |
| 2026-12-09 | `mvnw verify`, after log redaction | 101 tests: **101 passed, 0 failed, 0 skipped** |
| 2026-12-09 | `npm test`, after the session-expiry fix | 29 tests in 7 files: **29 passed, 0 failed**; lint, typecheck and build clean |
| 2026-12-11 | `mvnw clean verify` after the 50-email evaluation | **169 passed, 0 failed, 0 skipped** (+`ExtractionEvaluationTest`, +1 validator test). Reader accuracy: see docs/EVALUATION.md |
| 2026-12-11 | `mvnw clean verify` after the correction form | **167 passed, 0 failed, 0 skipped** (+7 `CorrectionIntegrationTest`) |
| 2026-12-11 | `npm test` after the correction form | 38 tests in 10 files: **38 passed**; typecheck and lint clean (run from PowerShell: the Bash tool's sandbox sees a partial `node_modules`) |
| 2026-12-11 | Manual browser check, corrections | Edit details → CGPA cut-off 8.5 → "Edited by you", original quote kept as "What the email said", verdict recalculated to Not eligible; set back to 7.0 → Eligible criteria met again |
| 2026-12-11 | `mvnw verify` after follow-up handling | **160 passed, 0 failed, 0 skipped** (+3 reader tests, +6 `FollowUpIntegrationTest`) |
| 2026-12-11 | `npm test` after follow-up handling | 34 tests: **34 passed**; lint 0 problems; build OK |
| 2026-12-11 | Manual browser check, follow-ups | Pasted a deadline extension for the sample drive → "Deadline updated", detail shows the new date, "Changed from …" and an Updates entry. No console errors |
| 2026-12-11 | `mvnw verify`, full suite after Phase 2 slice 1 | **151 passed, 0 failed, 0 skipped** (MySQL 8.4 via Testcontainers) |
| 2026-12-11 | Manual browser check, Phase 2 slice 1 | Sample email → opportunity → detail with per-rule reasons, "From the email" quotes, demo badge, link confirmation; saving the profile recalculated the verdict live. No JavaScript errors |
| 2026-12-11 | Phase 2 slice 1, backend (targeted) | New unit tests **44 passed** (extraction pipeline 7, validator 10, normalizer 5, branch matcher 5, eligibility engine 14, architecture 3); `EmailToEligibilityIntegrationTest` **9 passed** on MySQL 8.4. **The full `mvnw verify` suite has not been re-run since** (Docker Desktop was stopped); profile code changed only to publish events |
| 2026-12-11 | `npm test` after Phase 2 slice 1 | 33 tests in 9 files: **33 passed**; lint 0 problems; build OK |
| 2026-12-09 | `npm test` (frontend, Node 22) | 28 tests in 6 files: **28 passed, 0 failed**; `npm run lint` 0 problems; `npm run build` OK |
| 2026-12-09 | Manual browser check (Vite + backend + MySQL) | register → onboarding (inline server validation) → dashboard → save priorities → sign out → sign in returns to the requested page; mobile 375 px and light/dark. Found and fixed a 4 px horizontal overflow on the mobile dashboard |

The MySQL-backed tests verified the V1 migration and the entity-to-schema mapping against MySQL 8.4. They also caught two bugs that the mocked tests missed: a lock-wait deadlock between registration and the audit write, and a SESSION cookie missing HttpOnly/SameSite outside embedded-server mode. Both are fixed (see DECISIONS.md ADR-016 and ADR-017).

## Conventions
- Time-dependent logic takes an injected `Clock`; tests use `MutableClock`.
- Each web test that hits a rate-limited endpoint uses its own fake client IP, so tests stay independent.
- Spring Session keeps sessions in MySQL behind the `SESSION` cookie, so integration tests carry that cookie between requests (not `MockHttpSession`), just as a browser does.
- Known quirk: spring-security-test's `csrf()` post-processor wraps the shared CSRF repository once it has been used. A test that checks the real CSRF cookie therefore runs in a fresh context (`@DirtiesContext`).
- **Don't run backend tests while the dev server (`mvnw spring-boot:run`) is running**: both use `backend/target`, and the build can leave a class file missing (`NoClassDefFoundError`). Stop the server or use `./mvnw clean verify`.
- Frontend tests mock `api/endpoints` (or the Axios adapter) instead of the network, and query the DOM by label and role, the way a screen-reader user would. A required field's label includes `*`, so match it with a regex (`/^Email/`).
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

## Manual verification checklist — Phase 1

Run the app first (docs/SETUP.md, or the README quick start). Use made-up data, for example `test.student@example.test`. Each step says what you should see. Tick it off, or note what differed.

### A. Accounts and security
| # | Do this | Expect |
|---|---|---|
| A1 | Open http://localhost:5173 | Landing page; the "Your academic profile" card says **Available** and the other cards say **In development** |
| A2 | Register with password `password123` | Inline error under Password: it is too common. No account is created |
| A3 | Register with a 9-character password | Inline error: at least 10 characters |
| A4 | Register properly | You land on **/onboarding**, signed in. Your first name appears in the welcome heading |
| A5 | Register again with the same email (in a private window) | "An account with this email already exists." |
| A6 | Sign out (arrow icon, top right), then sign in with a wrong password | "Invalid email or password." The message doesn't say whether the email exists |
| A7 | Get the password wrong **5 times**, then use the right one | Still "Invalid email or password." The account is locked for 15 minutes, with the same message, so attackers learn nothing |
| A8 | Signed out, open http://localhost:5173/app/profile?tab=skills | Redirected to `/login?next=…`; after signing in you land back on the Skills tab |
| A9 | Open `/login?next=//evil.example` while signed in | You stay on PlacementHub (`/app`), not another site (open-redirect protection) |
| A10 | DevTools → Application → Cookies | `SESSION` is **HttpOnly** and **SameSite=Lax**; `XSRF-TOKEN` is readable (by design: the app copies it into a header) |
| A11 | DevTools → Network → any `/api` response → Headers | `Content-Security-Policy`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `X-Request-Id` |
| A12 | From a terminal: `curl -i -X POST http://localhost:8080/api/v1/auth/logout` | `403` Problem Details JSON (no CSRF token, so the request is refused) |

### B. Profile and onboarding
| # | Do this | Expect |
|---|---|---|
| B1 | Academics: set **Active backlogs 2**, **Total backlogs ever 1**, then save | A red message under "Total backlogs ever" (from the server) and a "Please fix the highlighted fields" banner |
| B2 | CGPA `10.5`, then save | Blocked by the browser (max 10). Server rules are covered by automated tests |
| B3 | Leave Class 12 **and** Diploma empty, then save | Server error: one of them is required |
| B4 | Fix everything, then save | "Academic details saved." toast, and the wizard moves to Skills |
| B5 | Skills: type `reactjs` | Suggestion **React** (aliases work); Enter adds it at level 3 |
| B6 | Add Java, set it to 5 · Expert, then save | "Skills saved."; Preferences step |
| B7 | Preferences: add 2 roles and a city, CTC `8.5`, then Finish | Dashboard shows **Target ₹8.5 LPA** (stored as integer paise and converted back) |
| B8 | Profile → Career priorities: set every slider to 0 | Warning appears and Save is disabled (an all-zero weighting cannot rank anything) |
| B9 | Set Salary to 10, then save | "10 · Critical" is still there after a page reload |
| B10 | Open Profile → Academics in **two tabs**. Save a change in tab 1, then save in tab 2 | Tab 2 shows "This was changed somewhere else" with **Load latest**. No silent overwrite (optimistic locking, 409) |

### C. Dashboard and layout
| # | Do this | Expect |
|---|---|---|
| C1 | Dashboard | Your real academics; "No opportunities yet" (Phase 2). The checklist ticks what you completed. No invented numbers |
| C2 | Sidebar items Opportunities, Companies… | Greyed out with **Soon**; not clickable |
| C3 | Collapse the sidebar (panel icon), then reload | Stays collapsed |
| C4 | Theme button: Light → Dark → System, then reload | The choice is kept, with no white flash on reload in dark mode |
| C5 | Narrow the window to phone size (or DevTools device mode) | Hamburger menu opens a drawer; **Esc** closes it; no sideways scrolling |
| C6 | Keyboard only: Tab from the page top | First stop is "Skip to content"; every control shows a visible focus ring |
| C7 | While signed in, stop the backend, restart it, wait for it to come up, then save something | Works: sessions are stored in MySQL and survive a restart |
| C8 | Expire the session (sign out in another tab), then save in the first tab | You are taken to login, and the page you were on is remembered |

### D. Logs (privacy)
| # | Do this | Expect |
|---|---|---|
| D1 | Watch the backend terminal while you use the app | Each line shows a request id; email addresses would be printed as `a***@domain`; passwords and tokens never appear |
| D2 | Automated: `LogRedactorTest` | Emails, bearer tokens, `password=`/`token=` pairs, JWTs and long random keys are masked; ULIDs and UUIDs are kept |
