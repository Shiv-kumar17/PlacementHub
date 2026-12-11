# PlacementHub — Gmail, AI and External Data Strategy

> Status: Draft v0.1 · Last updated: 2026-12-09
> This is the most important "reality check" document. Read §1.3 and §5 before relying on any external integration.

## 1. Gmail integration

### 1.1 Flow
1. The student clicks **Connect Gmail**. The backend builds the consent URL (scope `gmail.readonly`, `access_type=offline`, `prompt=consent`, `include_granted_scopes=true`, plus `state` and PKCE).
2. Google redirects to `/api/v1/gmail/oauth/callback`. The backend exchanges the code, encrypts the refresh token and stores the connection.
3. **Initial backfill:** `messages.list` with `q = from:(<allow-list>) newer_than:60d` (or keyword-based if the allow-list is empty), capped at 500 messages.
4. **Incremental sync:** `history.list(startHistoryId, historyTypes=messageAdded)`. If it returns 404 because the historyId is too old, fall back to a bounded `messages.list` with `after:<last_success_epoch>`.
5. Fetch with `messages.get(format=full)`. Attachments come from `attachments.get` only for allowed MIME types under the size limit.

**Why read-only and server-side filtering:** the narrowest scope means less risk and makes verification easier. Using Gmail's own `q` filter means unrelated mail is never even downloaded, which is data minimization in practice.

### 1.2 Quotas
Gmail API usage is measured in quota units: per-project and per-user per-second limits, with `messages.get` costing more than `list`. With 30-minute syncs and fewer than 50 relevant messages per sync, usage stays far below the limits. On 429 or `rateLimitExceeded`: exponential backoff with jitter, then skip the user until the next cycle.

### 1.3 ⚠️ Verification reality check (important)
- `gmail.readonly` is a **restricted scope**. Making the app available to the general public needs **Google OAuth app verification plus an annual third-party security assessment (CASA)**. That process takes weeks, and the assessment usually costs money (often hundreds to thousands of USD). This is **not realistic for a student project**.
- **What works without verification:** keep the OAuth consent screen in **"Testing"** status and add up to **100 test users** by email address. Limitations:
  - test users see an "unverified app" warning screen;
  - **refresh tokens for apps in Testing status expire after 7 days**, so students must reconnect weekly. The app handles this with the `REAUTH_REQUIRED` status and a notification.
- **College Google Workspace admins** can block third-party apps or restricted scopes for their domain. If the college blocks it, Gmail connection will fail no matter what code we write.
- **Mitigations built into the plan:**
  1. The **`.eml` upload and paste** ingestion paths (FR M3) use the same pipeline without Gmail.
  2. **Synthetic inbox mode** for demos and interviews: 50 fixture emails go through the real pipeline.
  3. The `MailSource` interface keeps Gmail swappable (for example Microsoft Graph for Outlook colleges, or an IMAP forwarder later).
- **For interviews:** being able to explain *why* the app runs in Testing mode, and what verification would require, is a strength, not a weakness.

## 2. Email processing pipeline
```
RawEmail → Normalizer (MIME decode, HTML→text via jsoup, signature/quote trimming)
        → RelevancePreFilter (sender allow-list ∪ keyword score ≥ threshold)  ── irrelevant → metadata only
        → AttachmentParser (PDFBox / POI, size + safety limits)
        → Deduplicator (content_hash, thread_id)
        → Classifier (provider) → if UNRELATED stop
        → Extractor (provider, schema v1)
        → ExtractionValidator (deterministic)
        → OpportunityMatcher (new vs follow-up update vs duplicate)
        → domain events (eligibility, notifications, status suggestions)
```

## 3. AI integration

### 3.1 Provider-independent design
```java
public interface AiProvider {
    EmailClassification classify(EmailContent email);
    ExtractionResult extract(EmailContent email, ExtractionSchema schema);
    String summarize(SummaryRequest request);   // reviews, comparison, career narrative
}
```
Implementations: `MockAiProvider` (rules and regex, deterministic, no network, the default), `GeminiAiProvider` (REST via Spring `RestClient`), and a future `OllamaAiProvider` (local LLM, no data leaves the machine, which would be useful for real Gmail without a paid tier). The provider is selected with `AI_PROVIDER`, and `AiProcessingPolicy` (SECURITY.md §7) decides whether a given email may go to a remote provider.

**Why `RestClient` instead of the Google GenAI Java SDK:** we only need one endpoint (`generateContent`) with a JSON schema. A thin client is easier to mock, carries no SDK version churn, and keeps the HTTP layer visible for explanation. ADR-008 records this; it can be revisited.

### 3.2 Gemini usage
- Model: a current **Flash-tier** Gemini model, set through `GEMINI_MODEL` (no hard-coded model name; check the current model list when Phase 2 starts).
- `generationConfig.responseMimeType = application/json` plus a `responseSchema` that mirrors `extraction-schema v1`. Temperature 0.
- The prompt is versioned (`prompts/extraction-v1.txt`). `prompt_version` is stored on each `extraction_run`.
- Cost control: classify only pre-filtered emails, extract only those classified as relevant, cache by `content_hash`, and cap calls per user per day.
- Free-tier rate limits are low (requests per minute and per day). A queue plus backoff handles bursts, and the scheduler drains `PENDING_EXTRACTION` later.

### 3.3 Extraction schema (v1, excerpt)
```json
{
  "classification": "NEW_OPPORTUNITY | INTERNSHIP | REGISTRATION_REMINDER | SHORTLIST | ONLINE_ASSESSMENT | INTERVIEW_SCHEDULE | RESULT | DEADLINE_CHANGE | CANCELLATION | UNRELATED",
  "opportunities": [{
    "companyName": "string|null", "companyWebsite": "string|null",
    "jobTitle": "string|null", "employmentType": "FULL_TIME|INTERNSHIP|INTERN_PPO|null",
    "ctc": {"amount": "number|null", "unit": "LPA|INR_PER_YEAR|INR_PER_MONTH|null", "rawText": "string|null"},
    "minCgpa": "number|null", "eligibleBranchesRaw": ["string"], "gradYears": ["integer"],
    "maxActiveBacklogs": "integer|null", "mandatorySkills": ["string"], "preferredSkills": ["string"],
    "registrationDeadline": "ISO-8601 string|null", "deadlineTimezoneStated": "boolean",
    "registrationLink": "string|null", "bondDetailsRaw": "string|null",
    "evidence": {"<fieldName>": "short quote from the email supporting the value"}
  }]
}
```
**The `evidence` quotes are key to the "never invent" rule.** The validator checks that each evidence quote actually appears in the source text (after whitespace normalization). If it does not, the field is nulled and flagged as `UNSUPPORTED_BY_SOURCE`. This is how hallucinated values get caught automatically.

### 3.3a The rule-based reader today (`MockAiProvider`, `mock-rules-v2`)
The default provider is a set of regular expressions tuned to common Indian placement-cell phrasing: `Company:`/`Role:` lines and "X is visiting… for the role of Y" sentences, `CTC: 12 LPA` / `₹6,50,000 per annum` / `Stipend: 25k per month`, `CGPA 7.0 and above`, `60% in 10th and 12th`, backlog rules, branch lists, `Batch: 2027`, skill lists and deadlines such as `15th Dec, 6 PM` (no year → the next such date; no zone → IST, flagged). One email may list several companies (`Company:` sections share the lines before the first one).
**Known limits:** criteria written as prose ("should not have scored below seven"), tables flattened into odd text, CTC ranges (the lower bound is taken and the raw text kept), and unusual wording are missed and stay **unknown**, never guessed. Follow-up emails: for a deadline change the reader extracts the new date (preferring the date after "extended to"); which opportunity it applies to is decided by deterministic matching in the opportunity module (ADR-023).

### 3.4 Evaluation
A 50-email synthetic gold set in `test/resources/emails` with expected JSON. A test harness reports field-level precision and recall for each provider. Numbers are reported only after they have actually been measured: see **docs/EVALUATION.md** (rule-based reader v2, 2026-12-11: tuning F1 100%, held-out F1 97%, with the caveat that the same author wrote reader and corpus).

## 4. Company data — what is realistically available

| Source | What it gives | Access | Licence / terms | Plan |
|---|---|---|---|---|
| **Wikipedia REST API** (page summary) | Overview paragraph, thumbnail | Free, no key; requires a descriptive User-Agent | Text CC BY-SA, so **attribution is required** | ✅ Use, show "Source: Wikipedia, retrieved <date>" |
| **Wikidata API / SPARQL** | Founded year, HQ, industry, website, employee count (sometimes) | Free, no key | CC0 | ✅ Use for structured facts |
| Company official website / careers page | Products, careers URL | Link only | Site ToS | ✅ Store and display links; **no crawling** in the MVP |
| Crunchbase, PitchBook | Funding, size | Paid API | Commercial | ❌ Out of scope; listed as a future enhancement |
| MCA (Indian company registry) | Registration and financial filings | Portal, no open API | — | ❌ Link out only |
| Admin / curated entry | Classification, tech stack | Manual | Our own | ✅ Provenance = ADMIN |

Many Indian startups, mid-size service companies and GCCs **have no Wikipedia page**. Those profiles will legitimately show "No verified public data". That is the correct behaviour, not a bug.

## 5. Employee reviews and salary data — availability assessment

| Source | API? | Verdict |
|---|---|---|
| Glassdoor | Public API discontinued; ToS forbids scraping | ❌ Outbound link only |
| AmbitionBox | No public API; ToS forbids scraping | ❌ Outbound link only |
| LinkedIn | Partner-only APIs; scraping is prohibited and actively litigated | ❌ Outbound link only |
| Indeed | Publisher/review APIs are not available for this use | ❌ Outbound link only |
| **First-party alumni reviews** | Ours | ✅ Primary real source |
| **Curated demo reviews** | Ours, synthetic, about *fictional* demo companies only | ✅ Badged "Demonstration data" |

**Consequence:** for real companies, the review section shows real counts **only from verified alumni** on the platform, plus external links. It will often be empty early on, and the UI has proper empty states for this. Sentiment analysis runs on alumni and demo reviews. Synthetic reviews are **never** attached to real company names.

## 6. Cost of living and salary breakdown

| Source | Verdict |
|---|---|
| Numbeo API | Paid licence; ToS forbids scraping → ❌ |
| Government data (CPI, NSSO) | Not at city-expense granularity → limited use |
| **Curated city dataset** (about 15 Indian tech cities), compiled by hand from public sources with source names, URLs and an as-of date | ✅ Labeled "Estimate — compiled <date>", editable by the student |
| **Manual input** | ✅ Always available, and the default for cities with no data |

In-hand salary: deterministic Java calculator, configurable per financial year (`tax-rules/FY2026-27.yml`: slabs, standard deduction, rebate, cess, employee PF at 12% of basic, with basic assumed at 40–50% of fixed (editable)). Shown as an **estimate**, never as exact. The tax rules must be re-checked against the current Union Budget before the demo.

## 7. Google Calendar (Phase 5, optional)
Scope `calendar.events` is *sensitive*, not restricted, so verification is lighter, but it is still needed for public use. It only ever creates events the student explicitly asks for.
