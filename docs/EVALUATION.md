# PlacementHub — Email reader evaluation

> Last measured: 2026-12-11 · Reader: `MockAiProvider` (rule-based, no AI service) + `ExtractionValidator`
> Re-run: `cd backend; .\mvnw.cmd test -Dtest=ExtractionEvaluationTest` → report in `backend/target/extraction-evaluation.md`

## What is measured
The labelled corpus in `backend/src/test/resources/emails` has **50 fictional placement-cell emails**,
each with the values a careful human would extract (labelling rules: the corpus `README.md`).
It is split into a **tuning set (35)**, whose mistakes may be looked at to improve the reader, and a
**held-out set (15)**, which is never tuned on, so its score shows how the reader does on wording it
wasn't adjusted for.

For each of 16 fields: **correct**, **wrong** (counts against precision and recall), **missed**, or
**invented** (a value where the email states none). F1 is the balance of precision and recall.
Category accuracy is whether the email was recognised as a new drive, a follow-up kind, or unrelated.

## Results
| Set | Rules | Category | Right action | Field precision | Field recall | **Field F1** |
|---|---|---|---|---|---|---|
| Tuning (35) | v1 (before) | 91% | 94% | 97% | 90% | **93%** |
| Tuning (35) | v2 (after) | 100% | 100% | 100% | 99% | **100%** (rounded; 2 misses left) |
| Held-out (15) | v1 (before) | 100% | 100% | 99% | 97% | **98%** |
| Held-out (15) | v2 (after) | 100% | 100% | 97% | 97% | **97%** |

**Held-out got slightly worse** after tuning (branches F1 93% → 88%): one of the new branch rules
made a wrong guess on an unseen email. That mistake was deliberately not inspected or patched,
because fixing it would turn the held-out set into a second tuning set.

### What changed in v2 (general rules, from tuning-set mistakes)
- `|` accepted as a label separator (plain-text tables); labels found after `;` or `|` mid-line.
- Branches read from "Open to:" lines and from branch-like pieces of "Eligibility:" lines.
- In multi-company emails, a line saying "for all / for both" applies to every company.
- Follow-ups: "revised **from** X **to** Y" takes Y.
- Webinars, talks and similar events without pay or academic criteria are unrelated.
- A specific subject ("Interview schedule") outranks a body word ("shortlisted").
- Reminder emails need fewer signals; "Register for X by tomorrow" yields X.
- Company names with "&", "M/s" prefixes, "is offering"; titles from "X is recruiting Y".
- "should not have any backlogs" = 0 (reader and validator); "Stipend during training:"; "Submit … by".

### Mistakes left on the tuning set (2, kept on purpose)
- A role written only in parentheses inside a reminder ("(Software Developer, 8 LPA)").
- A skill mentioned in prose ("good Figma skills").
Matching these would be fitting the reader to individual sentences rather than to patterns.

## How to read these numbers (limits)
- **The same person wrote the reader and the emails.** The wording overlaps more than real
  placement emails will, so real-world accuracy will be **lower**. Treat these as an upper bound
  and a regression baseline, not as accuracy on real inboxes.
- 50 emails is small: one mistake moves a field's score by several points.
- Real emails add things this corpus lacks: forwarded threads, signatures, tables that arrive as
  images, PDFs and spreadsheets.
- The same harness will compare a real AI provider (Gemini) against the rules on identical emails.

## Regression guard
`ExtractionEvaluationTest` fails if tuning F1 < 95%, held-out F1 < 90% or held-out category
accuracy < 90%. The floors sit below today's scores so they catch real regressions, not noise.
