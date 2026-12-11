# PlacementHub — Database Design

> Status: Draft v0.1 · MySQL 8.4 LTS · InnoDB · `utf8mb4_0900_ai_ci` · Flyway migrations
> Last updated: 2026-12-09

## 1. Key design decisions

1. **Opportunities are per user, companies are global.** An opportunity comes from *a student's private inbox*, so sharing it with other students would disclose their email content. Companies hold only public information, so they are shared and deduplicated. (A "share with my college" opt-in may come later.)
2. **The brief's entity list has been refined:**
   - `AcademicRecords` is merged into `student_profiles`. It was a 1:1 relationship with no history requirement, so a separate table adds a join and no value.
   - `EligibilityRequirements` is split: scalar rules become columns on `opportunity_requirements` (1:1), and multi-valued rules move to `opportunity_eligible_branches` and `opportunity_skills`.
   - `InterviewRounds` is split into `opportunity_rounds` (what the company announced) and `application_events` (what happened to *this* student).
   - New tables: `extraction_runs` (AI audit trail), `opportunity_source_emails` (one opportunity, many emails), `opportunity_field_overrides` (student corrections), `email_attachments`, `content_reports`, `review_summaries`.
3. **Surrogate keys:** `BIGINT AUTO_INCREMENT` internally. Public APIs expose a `public_id CHAR(26)` (ULID) for user-facing resources, so IDs are not guessable or enumerable.
4. **Timestamps:** every table has `created_at` and `updated_at` as `DATETIME(6)` in UTC. Mutable aggregates have `version INT` for optimistic locking.
5. **Money:** values in paise use `BIGINT` (never FLOAT). CGPA uses `DECIMAL(4,2)`. Percentages use `DECIMAL(5,2)`.
6. **Enums** are stored as `VARCHAR(32)` with `@Enumerated(STRING)`, not MySQL `ENUM`, because adding a value then needs no table rewrite.
7. **Soft delete** is used only where moderation needs it (reviews and experiences). User deletion is a **hard delete** that cascades, so a student's data really is gone.
8. **Demo data:** an `is_demo BOOLEAN` column on `companies`, `company_reviews`, `location_cost_profiles` and the seeded opportunities.

## 2. ER diagram (core)

```mermaid
erDiagram
  users ||--|| student_profiles : has
  users ||--o{ student_skills : has
  skills ||--o{ student_skills : ""
  users ||--o| career_preferences : sets
  users ||--o| gmail_connections : connects
  gmail_connections ||--o{ email_sync_runs : logs
  users ||--o{ source_emails : owns
  source_emails ||--o{ email_attachments : has
  source_emails ||--o{ extraction_runs : "processed by"
  users ||--o{ opportunities : owns
  companies ||--o{ opportunities : "offered by"
  opportunities ||--|| opportunity_requirements : has
  opportunities ||--o{ opportunity_eligible_branches : allows
  opportunities ||--o{ opportunity_skills : requires
  skills ||--o{ opportunity_skills : ""
  opportunities ||--o{ opportunity_rounds : has
  opportunities ||--o{ opportunity_source_emails : "evidenced by"
  source_emails ||--o{ opportunity_source_emails : ""
  opportunities ||--o{ opportunity_field_overrides : "corrected by"
  opportunities ||--o| eligibility_results : "evaluated as"
  opportunities ||--o| applications : "tracked as"
  applications ||--o{ application_events : timeline
  applications ||--o{ status_suggestions : "suggested by email"
  opportunities ||--o{ career_fit_scores : scored
  users ||--o{ notifications : receives
  users ||--o{ notification_preferences : configures
  users ||--o{ resumes : uploads
  resumes ||--o{ resume_analyses : analyzed
```

```mermaid
erDiagram
  companies ||--o{ company_classifications : "tagged"
  companies ||--o{ company_facts : describes
  company_data_sources ||--o{ company_facts : "source of"
  companies ||--o{ company_reviews : reviewed
  company_reviews ||--o{ review_aspect_ratings : rates
  companies ||--o{ review_summaries : summarized
  users ||--o| alumni_profiles : "may be"
  alumni_profiles ||--o{ interview_experiences : writes
  companies ||--o{ interview_experiences : about
  users ||--o{ content_reports : files
  location_cost_profiles ||--o{ user_expense_overrides : "customized by"
  users ||--o{ user_expense_overrides : ""
```

## 3. Tables

Legend: **PK** primary key · **FK** foreign key · **UQ** unique · **IX** index. Every table also has `created_at` and `updated_at`.

### Identity and profile
| Table | Columns (main) | Keys / indexes |
|---|---|---|
| `users` ✅ V1 | id, public_id, email (normalized), full_name, password_hash NULL, google_sub NULL, role (STUDENT/ADMIN), status (ACTIVE/DISABLED/DELETION_PENDING), email_verified, failed_login_count, locked_until, last_login_at, version | UQ(email), UQ(public_id), UQ(google_sub), CHECK(role), CHECK(status) |
| `student_profiles` ✅ V2 | user_id PK/FK (CASCADE), college_name, degree, branch_code FK, specialization, graduation_year, current_semester, cgpa DECIMAL(4,2), class10_percentage, class12_percentage NULL, diploma_percentage NULL, active_backlogs, historical_backlogs (includes active), timezone, version | IX(graduation_year, branch_code); CHECKs on cgpa 0–10, percentages 0–100, semester 1–12, historical ≥ active |
| `branches` ✅ V2 | code PK (CSE, IT, ECE, AIML...), name, sort_order | reference data, upserted by `R__reference_data.sql` |
| `skills` ✅ V2 | id, canonical_name, normalized_name, category (LANGUAGE/FRAMEWORK/TOOL/CONCEPT/SOFT) | UQ(normalized_name); about 90 seeded |
| `skill_aliases` ✅ V2 | alias_normalized PK, skill_id FK | "js" maps to JavaScript, "k8s" to Kubernetes; a table rather than a JSON column so lookups use an index |
| `student_skills` ✅ V2 | user_id FK, skill_id FK, proficiency (1–5), source (MANUAL/RESUME), created_at | PK(user_id, skill_id), IX(skill_id) |
| `student_certifications` ✅ V2 | id, user_id FK, name, issuer, issued_on, credential_url | IX(user_id) |
| `student_preferences` ✅ V2 | user_id PK/FK, expected_ctc_paise, career_goals TEXT, version | — |
| `student_preferred_roles` / `student_preferred_locations` ✅ V2 | user_id FK, role / location | PK(user_id, value): one row per item (collection tables, ADR-019) |
| `career_preferences` ✅ V2 | user_id PK/FK, w_salary, w_career_growth, w_learning, w_work_life_balance, w_job_security, w_company_type, w_job_role, w_location, w_tech_stack, w_employment_conditions (TINYINT 0–10), version | CHECK each 0–10 and sum > 0 |
| `career_preferred_company_types` ✅ V2 | user_id FK, company_type | PK(user_id, company_type), CHECK in the six categories |

### Gmail and email processing
| Table | Columns | Keys / indexes |
|---|---|---|
| `gmail_connections` | id, user_id FK, google_email, scopes, refresh_token_enc VARBINARY, token_key_version, access_token_enc NULL, access_expires_at, last_history_id, status (ACTIVE/REAUTH_REQUIRED/DISCONNECTED), sender_allowlist JSON, keyword_filters JSON, sync_interval_min, next_sync_at, sync_locked_until, last_success_at | UQ(user_id), IX(status, next_sync_at) |
| `email_sync_runs` | id, connection_id FK, trigger (MANUAL/SCHEDULED/UPLOAD), started_at, finished_at, status (RUNNING/SUCCESS/PARTIAL/FAILED), fetched, relevant, extracted, failed, error_code, error_message_redacted | IX(connection_id, started_at DESC) |
| `source_emails` | id, user_id FK, gmail_message_id NULL, gmail_thread_id, origin (GMAIL/UPLOAD/PASTE/SYNTHETIC), sender, subject, received_at, content_hash CHAR(64), body_text MEDIUMTEXT NULL, classification, classification_confidence, processing_status (SKIPPED/PENDING_EXTRACTION/EXTRACTED/FAILED/NEEDS_REVIEW), retain_until | UQ(user_id, gmail_message_id), IX(user_id, content_hash), IX(user_id, received_at), IX(processing_status) |
| `email_attachments` | id, source_email_id FK, filename, mime_type, size_bytes, sha256, extracted_text MEDIUMTEXT NULL, parse_status | IX(source_email_id) |
| `extraction_runs` | id, source_email_id FK, provider (MOCK/RULES/GEMINI), model, prompt_version, schema_version, status, latency_ms, input_tokens, output_tokens, raw_output JSON NULL (30-day retention), validation_issues JSON | IX(source_email_id) |

### Companies and opportunities
| Table | Columns | Keys / indexes |
|---|---|---|
| `companies` | id, public_id, name, normalized_name, domain NULL, website, careers_url, logo_url, headquarters, founded_year, industry, size_band, overview TEXT, wikidata_qid NULL, is_demo, data_refreshed_at, refresh_after | UQ(normalized_name), UQ(domain), FULLTEXT(name) |
| `company_aliases` | company_id FK, alias_normalized | PK(alias_normalized) — maps "TCS" to "Tata Consultancy Services" |
| `company_classifications` | company_id FK, category (PRODUCT/SERVICE/STARTUP/MNC/GCC/CONSULTING), provenance (SOURCE/ADMIN/AI_SUGGESTED), source_id NULL | PK(company_id, category) |
| `company_data_sources` | id, provider (WIKIPEDIA/WIKIDATA/OFFICIAL_SITE/MANUAL/DEMO), url, license, retrieved_at | IX(provider) |
| `company_facts` | id, company_id FK, fact_key (e.g. HQ, FOUNDED, PRODUCTS, TECH_STACK, OFFICES), value_text, source_id FK, confidence, retrieved_at | IX(company_id, fact_key) |
| `opportunities` | id, public_id, user_id FK, company_id FK, title, normalized_role, role_family, employment_type (FULL_TIME/INTERNSHIP/INTERN_PPO), description TEXT, internship_duration_weeks, ctc_paise, fixed_paise, variable_paise, stipend_monthly_paise, currency, locations JSON, work_mode (ONSITE/HYBRID/REMOTE/UNKNOWN), registration_deadline, drive_date, registration_url, bond_months, bond_amount_paise, probation_months, notice_period_days, status (OPEN/CLOSED/CANCELLED/COMPLETED), confidence, is_demo, version | IX(user_id, status, registration_deadline), IX(user_id, company_id), UQ(user_id, company_id, normalized_role, drive_window_key) |
| `opportunity_requirements` | opportunity_id PK/FK, min_cgpa, min_class10_pct, min_class12_pct, max_active_backlogs, max_historical_backlogs, grad_years JSON, extra_conditions TEXT | — |
| `opportunity_eligible_branches` | opportunity_id FK, branch_code FK | PK(opportunity_id, branch_code) |
| `opportunity_skills` | opportunity_id FK, skill_id FK, requirement (MANDATORY/PREFERRED) | PK(opportunity_id, skill_id) |
| `opportunity_rounds` | id, opportunity_id FK, seq, round_type (OA/TECHNICAL/HR/GD/OTHER), scheduled_at NULL, mode, notes | UQ(opportunity_id, seq) |
| `opportunity_source_emails` | opportunity_id FK, source_email_id FK, relation (CREATED/UPDATED_DEADLINE/CANCELLED/SHORTLIST/RESULT/OTHER), applied_at | PK(opportunity_id, source_email_id) |
| `opportunity_field_overrides` | id, opportunity_id FK, field_path, old_value JSON, new_value JSON, user_id FK | IX(opportunity_id) |
| `eligibility_results` | opportunity_id PK/FK, user_id FK, verdict (ELIGIBLE/NOT_ELIGIBLE/UNCERTAIN), rule_results JSON (rule, outcome, reason), profile_version, requirements_hash, computed_at | IX(user_id, verdict) |

### Decision support
| Table | Columns | Keys / indexes |
|---|---|---|
| `company_reviews` | id, company_id FK, source (ALUMNI/DEMO/LICENSED), author_user_id NULL, role, location, employment_status, overall_rating, pros, cons, review_date, external_url, is_demo, moderation_status, deleted_at | IX(company_id, review_date) |
| `review_aspect_ratings` | review_id FK, aspect (WLB/CULTURE/SALARY/SECURITY/MANAGEMENT/LEARNING/GROWTH/PROMOTION/WORKLOAD), rating 1–5 | PK(review_id, aspect) |
| `review_summaries` | id, company_id FK, positive_themes JSON, negative_themes JSON, review_count, date_from, date_to, source_mix JSON, provider, generated_at | IX(company_id, generated_at) |
| `location_cost_profiles` | id, city, state, tier, rent_shared_paise, rent_single_paise, food_paise, transport_paise, utilities_paise, other_paise, tech_ecosystem_notes, source_name, source_url, as_of_date, is_demo | UQ(city) |
| `user_expense_overrides` | user_id FK, location_id FK, overrides JSON | PK(user_id, location_id) |
| `career_fit_scores` | opportunity_id FK, user_id FK, score DECIMAL(5,2) NULL, coverage DECIMAL(5,2), factor_breakdown JSON, weights_hash, computed_at | PK(opportunity_id, user_id) |
| `resumes` | id, public_id, user_id FK, storage_key, original_filename, sha256, size_bytes, is_active, parsed_text MEDIUMTEXT | IX(user_id, is_active) |
| `resume_analyses` | id, resume_id FK, opportunity_id NULL, extracted_skills JSON, match_score, missing_mandatory JSON, missing_preferred JSON, suggestions JSON, provider, created_at | IX(resume_id) |

### Tracking, notifications and community
| Table | Columns | Keys / indexes |
|---|---|---|
| `applications` | id, public_id, user_id FK, opportunity_id FK, status (12 values), status_changed_at, notes, version | UQ(user_id, opportunity_id), IX(user_id, status) |
| `application_events` | id, application_id FK, type (STATUS_CHANGE/OA/INTERVIEW/RESULT/NOTE), from_status, to_status, scheduled_at, source_email_id NULL, actor (USER/SYSTEM) | IX(application_id, created_at), IX(scheduled_at) |
| `status_suggestions` | id, application_id FK, source_email_id FK, suggested_status, evidence_snippet, state (PENDING/ACCEPTED/DISMISSED) | IX(application_id, state) |
| `notifications` | id, user_id FK, type, title, body, entity_type, entity_id, dedupe_key, read_at NULL | UQ(user_id, dedupe_key), IX(user_id, read_at, created_at) |
| `notification_preferences` | user_id FK, type, in_app, email | PK(user_id, type) |
| `alumni_profiles` | user_id PK/FK, verification_status (PENDING/VERIFIED/REJECTED), verification_method (COLLEGE_EMAIL_OTP/ADMIN), grad_year, current_company_id NULL, display_mode (ANONYMOUS/NAMED) | IX(verification_status) |
| `interview_experiences` | id, public_id, author_user_id FK, company_id FK, role, year, outcome, rounds JSON, questions TEXT, training_notes, culture_notes, growth_notes, salary_progression JSON, advice TEXT, is_anonymous, moderation_status, deleted_at | IX(company_id, moderation_status) |
| `content_reports` | id, reporter_user_id FK, target_type, target_id, reason, status (OPEN/RESOLVED/DISMISSED), resolved_by | IX(status), UQ(reporter_user_id, target_type, target_id) |
| `audit_events` ✅ V1 | id, user_id NULL (FK, ON DELETE SET NULL), action (REGISTER/LOGIN_SUCCESS/LOGIN_FAILURE/ACCOUNT_LOCKED/LOGOUT; later GMAIL_CONNECT, DATA_EXPORT, ...), created_at | IX(user_id, created_at) — no PII payloads |
| `SPRING_SESSION`, `SPRING_SESSION_ATTRIBUTES` | Spring Session JDBC standard schema | — |

## 4. N+1 query and performance notes
- The opportunity list uses a **projection query** that joins company, eligibility verdict and application status in one SELECT. Pagination happens in SQL.
- Detail pages use `@EntityGraph` for requirements, branches and skills.
- `spring.jpa.open-in-view=false`, so lazy loading cannot happen accidentally in controllers.
- Hibernate statistics and a query-count assertion in integration tests catch N+1 regressions.

### Implemented so far (V3, Phase 2 slice 1)
`V3__emails_and_opportunities.sql` creates `source_emails`, `extraction_runs`, `companies` (name only), `opportunities` + `opportunity_requirements`, `opportunity_eligible_branches`, `opportunity_unmatched_branches`, `opportunity_grad_years`, `opportunity_skills`, `opportunity_field_evidence`, `opportunity_source_emails` and `eligibility_results`. Differences from the tables above are recorded in DECISIONS.md ADR-022. `V5__opportunity_overrides.sql` adds `opportunity_field_overrides` (student corrections, old/new value as JSON). `V4__opportunity_events.sql` adds `opportunity_events` (change history from follow-up emails; the source email reference is set to NULL if that email is deleted, so history survives). Gmail tables, attachments, rounds and field overrides come in later migrations.

## 5. Migration and seed strategy
- `V1__identity_profile.sql`, `V2__gmail_email.sql`, `V3__companies_opportunities.sql`, ... one migration per phase. Migrations are never edited after they are merged.
- `R__reference_data.sql` (repeatable): branches, skills dictionary, notification types.
- Demo seed (`dev` profile only, `db/demo/`): 3 synthetic students, 15 synthetic companies labeled `is_demo`, 50 synthetic placement emails stored as `.eml` fixtures, and demo reviews. Synthetic companies use **fictional names** (for example "Nimbus Analytics Pvt Ltd") so no demo data can be mistaken for facts about a real company.

## 6. Data retention
| Data | Retention |
|---|---|
| Irrelevant email (classification UNRELATED) | Metadata only (message ID, hash, date). The body is never stored. |
| Relevant email body and attachments text | 90 days (configurable), then the body is nulled; structured data is kept |
| `extraction_runs.raw_output` | 30 days |
| Resumes | Until replaced or deleted by the user |
| Everything | Deleted on account deletion (cascade), with token revocation at Google |
