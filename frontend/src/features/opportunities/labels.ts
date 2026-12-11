import type { EmploymentType, RuleOutcome, Verdict } from "../../api/types";
import type { Tone } from "../../components/ui/Badge";

export const EMPLOYMENT_LABELS: Record<EmploymentType, string> = {
  FULL_TIME: "Full-time",
  INTERNSHIP: "Internship",
  INTERN_PPO: "Internship + PPO",
};

export const VERDICT_META: Record<Verdict, { label: string; tone: Tone; summary: string }> = {
  ELIGIBLE: { label: "Eligible", tone: "success", summary: "You meet every criterion the email states." },
  NOT_ELIGIBLE: { label: "Not eligible", tone: "danger", summary: "At least one stated criterion rules you out." },
  UNCERTAIN: { label: "Check details", tone: "warning", summary: "Something needs a manual check before you apply." },
};

export const OUTCOME_LABELS: Record<RuleOutcome, string> = {
  PASS: "Meets",
  FAIL: "Doesn't meet",
  UNKNOWN: "Check",
  NOT_STATED: "Not mentioned",
};

export const RULE_LABELS: Record<string, string> = {
  MIN_CGPA: "CGPA",
  CLASS_10: "Class 10",
  CLASS_12: "Class 12",
  BRANCH: "Branch",
  GRADUATION_YEAR: "Batch",
  ACTIVE_BACKLOGS: "Active backlogs",
  HISTORICAL_BACKLOGS: "Backlog history",
  MANDATORY_SKILLS: "Required skills",
  EXTRA_CONDITIONS: "Other conditions",
};

/** Human names for fields in `unknownFields` and `evidence`. */
export const FIELD_LABELS: Record<string, string> = {
  companyName: "Company",
  companyWebsite: "Website",
  title: "Role",
  jobTitle: "Role",
  employmentType: "Type",
  compensation: "Pay",
  ctc: "CTC",
  stipend: "Stipend",
  registrationDeadline: "Deadline",
  registrationUrl: "Registration link",
  registrationLink: "Registration link",
  minCgpa: "CGPA cut-off",
  minClass10Pct: "Class 10 cut-off",
  minClass12Pct: "Class 12 cut-off",
  eligibleBranches: "Eligible branches",
  eligibleBranchesRaw: "Eligible branches",
  gradYears: "Batch",
  maxActiveBacklogs: "Active backlogs",
  maxHistoricalBacklogs: "Backlog history",
  mandatorySkills: "Required skills",
  preferredSkills: "Good-to-have skills",
  bondDetailsRaw: "Bond",
  extraConditionsRaw: "Other conditions",
};

export function fieldLabel(field: string): string {
  return FIELD_LABELS[field] ?? field;
}
