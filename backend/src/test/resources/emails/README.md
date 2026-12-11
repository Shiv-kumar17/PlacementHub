# Synthetic placement-email corpus

50 **fictional** emails (every company, person and link is made up; links use `example.test`)
used to measure how well the email reader extracts opportunities. Each `NN-name.txt` email has
a `NN-name.expected.json` with the values a careful human would extract.

## Splits
| Split | Emails | Use |
|---|---|---|
| **tuning** | 01–35 | Look at mistakes here to improve the reader |
| **held-out** | 36–50 | Never tuned on: shows how the reader does on unseen wording |

## File format
`.txt`: a `Subject:` line, a `From:` line, a blank line, then the body.

`.expected.json`:
```json
{ "category": "NEW_OPPORTUNITY",
  "opportunities": [ { "companyName": "...", "jobTitle": "...", "ctcPaise": 120000000, ... } ],
  "followUp": { "newDeadline": "2026-12-22T11:30:00Z" } }
```
A field that is **absent means the email does not state it** (the reader should return nothing).

## Labelling rules
All emails are treated as received on **9 Dec 2026** (India).

- **Only what the email states.** No inference beyond the rules below; anything else is absent.
- **category**: one of the PRD labels (NEW_OPPORTUNITY, INTERNSHIP, REGISTRATION_REMINDER, SHORTLIST,
  ONLINE_ASSESSMENT, INTERVIEW_SCHEDULE, RESULT, DEADLINE_CHANGE, CANCELLATION, UNRELATED).
- **opportunities**: one per company announced. An announcement without a company name has none
  (nothing can be created without a company).
- **companyName / jobTitle**: as written (compared ignoring case, punctuation and legal suffixes
  such as "Pvt. Ltd.").
- **employmentType**: FULL_TIME only if "full-time" is stated; INTERNSHIP for internships;
  INTERN_PPO for internships that mention a PPO. Otherwise absent.
- **ctcPaise**: annual CTC in paise (1 LPA = 10,000,000 paise). A stated total wins over its parts;
  a range uses its lower bound.
- **stipendMonthlyPaise**: monthly stipend in paise ("25k" = ₹25,000).
- **minCgpa**: the CGPA cut-off (10-point). A percentage cut-off for graduation is not a CGPA.
- **minClass10Pct / minClass12Pct**: SSC/X/10th and HSC/XII/12th cut-offs. "60% throughout" or
  "60% in 10th and 12th" sets both.
- **maxActiveBacklogs / maxHistoricalBacklogs**: "no (active/pending) backlogs", "Backlogs: Nil"
  → active 0. "No history of backlogs" → both 0. Plain "no backlogs" → active 0 only.
- **branches**: branch codes from the catalog, or `"ALL"` for "all branches / streams". Names
  with no catalog code (e.g. "Metallurgy") are left out.
- **gradYears**: the eligible batch / passing-out years.
- **mandatorySkills**: required skills as written (compared ignoring case).
- **registrationDeadline**: ISO-8601 UTC. No time → 23:59 that day; no zone → IST; no year →
  the next such date after 9 Dec 2026.
- **registrationUrl**: the registration / application link.
- **followUp.newDeadline**: for deadline-change emails, the new deadline (same rules).
