# PlacementHub — Product Requirements Document

> Status: **Draft v0.1 — awaiting approval** · Last updated: 2026-12-09
> Owner: project author · Reviewer: Claude (engineering partner)

---

## 1. Problem statement

During campus placements, students at Indian engineering colleges receive dozens of placement emails a week from the placement cell. Each email has to be read in full, along with any PDF or Excel attachments. Students then have to:

- check eligibility by hand against CGPA, branch, backlog and percentage rules,
- look up each company on several websites to learn whether it is product-based or service-based, what employees say about it, and what the location costs,
- track deadlines, assessments and interviews in their own spreadsheets or calendars,
- decide which offers to pursue with no structured way to compare them.

As a result, students miss deadlines, apply to drives they are not eligible for, skip drives they are eligible for, and make relocation and career decisions without good information.

## 2. Product vision

PlacementHub is a **student-owned** placement assistant. It reads the student's own college inbox (read-only, with consent) and turns unstructured placement emails into structured opportunities. It then checks eligibility, adds company and location context, and helps the student decide and track applications. It does **not** depend on the college's placement system and needs no data entry by placement officers.

## 3. Target users and personas

| Persona | Description | Primary needs |
|---|---|---|
| **Final-year student (primary)** | 3rd/4th-year B.Tech/BE student going through on-campus placements | Never miss an eligible drive; compare offers; track rounds |
| **Pre-final student (internships)** | 2nd/3rd-year student looking for summer internships | Find internship drives; check skill gaps |
| **Alumni / senior (contributor)** | Graduate who has been through a company's hiring process | Share interview experiences anonymously and safely |
| **Moderator (internal)** | Project admin (the author at first) | Verify alumni, moderate reported content, curate demo data |

> ⚠️ **Missing requirement found:** the brief does not define a moderator or admin role, but alumni verification and review moderation (Module 14) require one. This plan adds a minimal `ADMIN` role.

## 4. Goals and non-goals

### Goals
1. Turn a placement email into a reviewed, structured opportunity in under a minute, with no manual copying.
2. Give a deterministic, explainable eligibility verdict for every opportunity.
3. Give decision support that is grounded in evidence, explainable, and honest about missing data.
4. Be secure and private enough to handle real student email data responsibly.
5. Be an interview-ready codebase: clean architecture, tests, documentation, and reproducible setup.

### Non-goals
- Submitting applications, accepting offers, or acting on external portals for the student.
- Scraping Glassdoor, LinkedIn, AmbitionBox, Indeed or any site that forbids it.
- Predicting the probability of selection, or guaranteeing salary or career outcomes.
- Replacing the college's placement management system.
- Native mobile apps (the web app is responsive instead).
- Microservices (the system is a modular monolith).

## 5. MVP definition

The MVP proves the **core loop**: *inbox → structured opportunity → eligibility → decision → tracking.*

### In the MVP (Phases 1–2, plus slices of 3–5)

| # | Capability | MVP scope |
|---|---|---|
| M1 | Auth and profile | Email/password and Google sign-in, onboarding wizard, full academic profile, skills, preferences |
| M2 | Gmail integration | Read-only OAuth connect and disconnect, manual and scheduled incremental sync, sender allow-list, keyword pre-filter, sync history, retries |
| M3 | Email ingestion fallback | Upload `.eml` files or paste email text (works without Gmail verification and is used for demos) |
| M4 | AI extraction | Pluggable `ExtractionProvider` with **Mock/Rule-based** (default) and **Gemini** (opt-in) implementations, strict JSON schema, validation, student review and correction, follow-up and duplicate detection |
| M5 | Eligibility engine | Deterministic Java rules with ELIGIBLE / NOT_ELIGIBLE / UNCERTAIN verdicts, per-rule reasons, automatic recalculation |
| M6 | Opportunities UI | List with filters, search, sort and pagination; detail page with the source email, extracted fields and eligibility explanation |
| M7 | Company profile (basic) | Auto-created company record; Wikipedia/Wikidata summary with source URL and retrieval date; manual classification |
| M8 | Application tracker | Kanban board with 12 statuses; manual updates; status *suggestions* from emails |
| M9 | Notifications (in-app) | New opportunity, newly eligible, deadline in 48h/24h; read/unread; deduplicated |
| M10 | Dashboard | Counts, upcoming deadlines, sync status, status funnel chart |

### After the MVP (Phases 3–5)
Employee reviews and sentiment, career growth analysis, location and cost of living, weighted recommendations, comparison, resume analysis, alumni reviews, advanced analytics, and Google Calendar.

**Why this cut:** everything after the MVP depends on structured opportunities and companies existing. Building the pipeline first means every later module has real data to work on.

## 6. Functional requirements

Requirement IDs (`FR-x.y`) are referenced from `TASKS.md` and from tests.

### Module 1 — Authentication and profile
- **FR-1.1** Register with email and password (BCrypt, minimum 10 characters, breached-pattern checks are optional) **or** sign in with Google (`openid email profile` only).
- **FR-1.2** Log in and log out. The session is invalidated on the server at logout.
- **FR-1.3** Onboarding wizard: personal details → academics → skills → preferences → connect Gmail (can be skipped).
- **FR-1.4** Profile fields: full name, college, email, degree, specialization/branch, graduation year, current semester, CGPA (0–10, 2 decimals), class 10 and 12 percentages (0–100), active and historical backlogs, skills (normalized), certifications, resume, preferred roles and locations, expected CTC, career goals, decision weights.
- **FR-1.5** A student can read and write only their own data (enforced in the service layer, see SECURITY.md).
- **FR-1.6** Account deletion removes all personal data and revokes Google tokens.

### Module 2 — Gmail integration
- **FR-2.1** Connect a college Gmail account through OAuth 2.0 with the `gmail.readonly` scope (incremental authorization, separate from login).
- **FR-2.2** Store the refresh token encrypted (AES-256-GCM). The browser never receives Google tokens.
- **FR-2.3** Disconnect: revoke the token at Google, delete the stored tokens, and optionally purge synced email bodies.
- **FR-2.4** Manual "Sync now", plus scheduled sync (default every 30 minutes, configurable, with jitter).
- **FR-2.5** Incremental sync with the Gmail `history.list` API using a stored `historyId`. If the `historyId` has expired (HTTP 404), fall back to a bounded `messages.list` query.
- **FR-2.6** Server-side Gmail search query built from the sender allow-list and keywords, for example `from:(placement@college.edu OR tnp@college.edu) newer_than:30d`.
- **FR-2.7** Two-stage relevance: a keyword/rule pre-filter first, then AI classification, only for emails that pass the pre-filter.
- **FR-2.8** Classification labels: NEW_OPPORTUNITY, INTERNSHIP, REGISTRATION_REMINDER, SHORTLIST, ONLINE_ASSESSMENT, INTERVIEW_SCHEDULE, RESULT, DEADLINE_CHANGE, CANCELLATION, UNRELATED.
- **FR-2.9** Idempotency: a unique key on `(user_id, gmail_message_id)`, plus a content hash to catch the same announcement forwarded twice.
- **FR-2.10** Sync history: start and end times, counts (fetched, relevant, extracted, failed), status, and a redacted error.
- **FR-2.11** Retries with exponential backoff and jitter on 429/5xx responses; mark the connection `REAUTH_REQUIRED` on `invalid_grant`.
- **FR-2.12** Parse `text/plain` and `text/html` (sanitized to text), and PDF (PDFBox) and XLSX/XLS (POI) attachments up to a size limit.
- **FR-2.13** Never ask for or store a Gmail password.

### Module 3 — AI extraction
- **FR-3.1** Extract the fields listed in the brief into a versioned JSON schema (`extraction-schema v1`). Every field may be `null`.
- **FR-3.2** One email can yield **0..n** opportunities (for example, a single mail announcing several companies).
- **FR-3.3** Validation layer (deterministic Java): dates parse and fall in a plausible window, URLs are http/https and well formed, CTC values are within plausible ranges, CGPA is between 0 and 10, percentages are between 0 and 100, branches map to a canonical list. A field that fails validation is set to `null` and flagged; it is never "fixed" by guessing.
- **FR-3.4** Every extracted field keeps a link to its source email and an `extraction_run` (provider, model, prompt version, and the raw output kept for 30 days).
- **FR-3.5** The student can review and correct any field. Corrections are stored as overrides and are never overwritten by later extractions.
- **FR-3.6** Follow-up detection: match to an existing opportunity on (company + role + drive window) and on thread ID. Apply updates such as a deadline change or cancellation as **change events**, not as new opportunities.
- **FR-3.7** Defenses against prompt injection (see SECURITY.md §6).

### Module 4 — Eligibility engine
- **FR-4.1** A pure-Java rule engine with no AI involved. Each rule returns `PASS | FAIL | UNKNOWN` with a human-readable reason.
- **FR-4.2** Rules: minimum CGPA (inclusive `>=`, compared with 2-decimal BigDecimal), class 10 and 12 percentages, branch, graduation year, active backlogs, historical backlogs, mandatory skills, and free-text extra conditions (always `UNKNOWN`, shown for manual review).
- **FR-4.3** Verdict: any FAIL gives NOT_ELIGIBLE; otherwise any UNKNOWN gives UNCERTAIN; otherwise ELIGIBLE.
- **FR-4.4** Preferred skills never affect the verdict. They feed the match score only.
- **FR-4.5** Recalculate when the profile changes, when requirements change, or when a correction is saved (via domain events).

### Module 5 — Company intelligence
- **FR-5.1** Get or create a company by normalized name and domain. A company is shared across users because company data is public.
- **FR-5.2** Fetch an overview from permitted sources (see INTEGRATIONS.md §4). Store each fact with its source URL, retrieval time and a freshness TTL.
- **FR-5.3** Multi-label classification: PRODUCT, SERVICE, STARTUP, MNC, GCC, CONSULTING. Each label has a provenance of `SOURCE`, `ADMIN` or `AI_SUGGESTED` (unverified).
- **FR-5.4** Show "Unknown" rather than inventing a value. Facts suggested by AI are labeled as such.

### Module 6 — Employee reviews
- **FR-6.1** Reviews come from: `ALUMNI` (first-party), `DEMO` (curated, clearly badged "Demonstration data"), or `LICENSED` (a future source, which needs a provider agreement).
- **FR-6.2** Aspect ratings for the ten aspects in the brief. AI summaries of positive and negative themes include the review count, date range and source mix.
- **FR-6.3** Outbound links to external review sites, with no scraping.

### Module 7 — Career growth analysis
- **FR-7.1** Rule-based factors (company type, role family, tech stack relevance, bond and notice terms) plus an AI narrative grounded **only** on stored evidence. Each point cites its evidence ID.
- **FR-7.2** Shows "Insufficient evidence" when coverage is below a threshold. Never guarantees outcomes.

### Module 8 — Location and cost of living
- **FR-8.1** A curated city dataset (rent, food, transport, utilities, other) with source and as-of date. The student can override any value.
- **FR-8.2** A salary breakdown that separates CTC, fixed, variable, gross and estimated in-hand pay. The in-hand estimate uses a configurable tax and PF model, labeled "estimate".
- **FR-8.3** Monthly savings = in-hand pay − expenses.
- **FR-8.4** If a city has no data, ask the student to enter expenses manually.

### Module 9 — Recommendation engine
- **FR-9.1** `CareerFit = Σ(score_i × w_i) / Σ(w_i)`, summed only over factors **with data**. Each score_i is normalized to 0–100.
- **FR-9.2** Data coverage = Σ(weights of available factors) / Σ(all weights). It is shown next to the score; when coverage is below 50%, the score is shown as "low confidence".
- **FR-9.3** If all weights are zero, the request is rejected with a validation error. Negative weights are rejected.
- **FR-9.4** Explanations list the top contributing and dragging factors.
- **FR-9.5** The UI includes a disclaimer: this is not a probability of selection.

### Module 10 — Comparison
- **FR-10.1** Compare 2–4 opportunities side by side across the attributes listed in the brief. Missing cells are shown as "—" with a tooltip.
- **FR-10.2** An AI trade-off summary generated **only from the comparison table's data**, cached per (opportunity set + profile version).

### Module 11 — Resume analysis
- **FR-11.1** PDF only, at most 5 MB. Checks magic bytes and MIME type, rejects encrypted or JavaScript-bearing PDFs, and stores the file outside the web root.
- **FR-11.2** Text extraction (PDFBox), then skill extraction (dictionary first, AI-assisted second), then matching against mandatory and preferred skills.
- **FR-11.3** A match score with its breakdown, missing skills, and a learning roadmap. It never invents experience.

### Module 12 — Application tracking
- **FR-12.1** Twelve statuses with an allowed transition graph. Any manual move is allowed, and moves that skip steps trigger a warning.
- **FR-12.2** Status suggestions from SHORTLIST, RESULT and similar emails. The student must accept a suggestion before it is applied.
- **FR-12.3** A timeline of events (assessments, interviews) with dates.

### Module 13 — Notifications
- **FR-13.1** In-app notifications for the eight event types in the brief, deduplicated on `(user, type, entity, dedupe_key)`.
- **FR-13.2** Per-type preferences. Email notifications and Google Calendar come in Phase 5.

### Module 14 — Alumni reviews
- **FR-14.1** Alumni verification by college-domain email OTP plus graduation year, **or** manual admin approval.
- **FR-14.2** Structured interview-experience form. Content is shown anonymously, but the internal author ID is kept for accountability.
- **FR-14.3** Report button, a moderation queue, and states PENDING → PUBLISHED / REJECTED / HIDDEN.

### Module 15 — Analytics dashboard
- **FR-15.1** The KPIs listed in the brief, with a date range filter and Recharts charts (funnel, timeline, eligibility split, skill readiness).

## 7. Non-functional requirements

| ID | Category | Requirement |
|---|---|---|
| NFR-1 | Security | OWASP ASVS L1 baseline; see SECURITY.md |
| NFR-2 | Privacy | Data minimization. Email bodies of irrelevant mails are never stored; relevant bodies are kept for 90 days by default (configurable); students can export and delete their data |
| NFR-3 | Performance | p95 API latency under 300 ms for reads (excluding AI calls); dashboard loads in under 2 s on a local setup |
| NFR-4 | Scalability | Designed for about 1,000 users per instance; sync jobs are bounded by a thread pool; stateless enough to run two instances later (session in the DB) |
| NFR-5 | Reliability | Retries with backoff; the pipeline is idempotent; if the AI provider fails, the email is queued as `PENDING_EXTRACTION` |
| NFR-6 | Availability | Graceful degradation: if Gmail, AI or company data is down, the rest of the app still works |
| NFR-7 | Maintainability | Modular monolith with a package per module; providers behind interfaces; at least 70% line coverage on the domain/service layer |
| NFR-8 | Accessibility | WCAG 2.1 AA target: keyboard navigation, focus rings, labels, contrast |
| NFR-9 | Observability | Structured JSON logs with a correlation ID, PII redaction, Actuator health endpoints |
| NFR-10 | Portability | `docker compose up` starts MySQL, the backend and the frontend |
| NFR-11 | Cost | Runs at ₹0 in development (mock AI, free tiers); paid AI is opt-in |
| NFR-12 | Honesty | All demo and synthetic data is labeled in the database (`is_demo`) and in the UI (badge) |

## 8. Success metrics (for the demo and portfolio)
- Extraction accuracy of at least 90% field-level precision on a 50-email synthetic test set (measured, not claimed).
- Eligibility engine: 100% of boundary-case tests pass.
- Zero cross-user data access in authorization tests.
- End-to-end demo: from a seeded inbox to a ranked recommendation in under 5 minutes.

## 9. Assumptions
- The student's college email is a Google Workspace account (Gmail). Colleges that use Outlook are out of scope at first; the `MailProvider` interface leaves room for Microsoft Graph later.
- Placement mail comes from a small set of known senders.
- The CGPA scale is 10. Percentages are out of 100. Other scales are a future enhancement.
- India-specific salary and tax context (₹, LPA, the new tax regime).

## 10. Open questions for the author
1. Which college domain(s) will be tested first? Is the college's Google Workspace admin likely to block unverified third-party apps? (See INTEGRATIONS.md §1.3.)
2. Is a hosted deployment required for the demo, or is a local Docker demo with a video enough? (This affects Google OAuth verification; see DECISIONS.md ADR-007.)
3. Is a paid Gemini tier acceptable later (about ₹0–500 a month at demo volume), or should we stay mock/local only?
4. Is email/password login needed, or is Google sign-in alone enough? (The recommendation is both; see ADR-004.)
