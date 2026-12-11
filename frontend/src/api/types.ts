// TypeScript mirrors of the backend DTOs (docs/API.md). Keep in sync with the Java records.

export type Role = "STUDENT" | "ADMIN";

export interface CurrentUser {
  id: string;
  email: string;
  fullName: string;
  role: Role;
  emailVerified: boolean;
}

export interface Money {
  amountPaise: number;
  currency: "INR";
}

export const DEGREE_TYPES = [
  { value: "BTECH", label: "B.Tech" },
  { value: "BE", label: "B.E." },
  { value: "BCA", label: "BCA" },
  { value: "BSC", label: "B.Sc" },
  { value: "MTECH", label: "M.Tech" },
  { value: "ME", label: "M.E." },
  { value: "MCA", label: "MCA" },
  { value: "MSC", label: "M.Sc" },
  { value: "INTEGRATED", label: "Integrated / Dual degree" },
  { value: "OTHER", label: "Other" },
] as const;

export type DegreeType = (typeof DEGREE_TYPES)[number]["value"];

export interface Profile {
  collegeName: string;
  degree: DegreeType;
  branchCode: string;
  branchName: string;
  specialization: string | null;
  graduationYear: number;
  currentSemester: number;
  cgpa: number;
  class10Percentage: number;
  class12Percentage: number | null;
  diplomaPercentage: number | null;
  activeBacklogs: number;
  historicalBacklogs: number;
  timezone: string;
  version: number;
  updatedAt: string;
}

export interface ProfileRequest {
  collegeName: string;
  degree: DegreeType | "";
  branchCode: string;
  specialization: string | null;
  graduationYear: number | null;
  currentSemester: number | null;
  cgpa: number | null;
  class10Percentage: number | null;
  class12Percentage: number | null;
  diplomaPercentage: number | null;
  activeBacklogs: number | null;
  historicalBacklogs: number | null;
  timezone?: string | null;
  version?: number | null;
}

export interface Branch {
  code: string;
  name: string;
}

export type SkillCategory = "LANGUAGE" | "FRAMEWORK" | "TOOL" | "CONCEPT" | "SOFT";

export interface Skill {
  name: string;
  category: SkillCategory;
}

export interface StudentSkill extends Skill {
  proficiency: number;
  source: "MANUAL" | "RESUME";
}

export interface SkillEntry {
  name: string;
  proficiency: number;
}

export interface Preferences {
  preferredRoles: string[];
  preferredLocations: string[];
  expectedCtc: Money | null;
  careerGoals: string | null;
  version: number | null;
}

export interface PreferencesRequest {
  preferredRoles: string[];
  preferredLocations: string[];
  expectedCtc: Money | null;
  careerGoals: string | null;
  version?: number | null;
}

export const COMPANY_CATEGORIES = [
  { value: "PRODUCT", label: "Product-based" },
  { value: "SERVICE", label: "Service-based" },
  { value: "STARTUP", label: "Startup" },
  { value: "MNC", label: "Multinational" },
  { value: "GCC", label: "Global Capability Centre" },
  { value: "CONSULTING", label: "Consulting" },
] as const;

export type CompanyCategory = (typeof COMPANY_CATEGORIES)[number]["value"];

export const CAREER_FACTORS = [
  { key: "salary", label: "Salary", hint: "CTC and in-hand pay" },
  { key: "careerGrowth", label: "Career growth", hint: "Promotions and progression" },
  { key: "learning", label: "Learning", hint: "Training, mentorship, new skills" },
  { key: "workLifeBalance", label: "Work-life balance", hint: "Hours and workload" },
  { key: "jobSecurity", label: "Job security", hint: "Stability of the role and company" },
  { key: "companyType", label: "Company type", hint: "Product, service, startup…" },
  { key: "jobRole", label: "Job role", hint: "How well the role matches what you want" },
  { key: "location", label: "Location", hint: "Your preferred cities" },
  { key: "techStack", label: "Tech stack", hint: "Technologies you would work with" },
  { key: "employmentConditions", label: "Employment terms", hint: "Bonds, notice period, probation" },
] as const;

export type CareerFactorKey = (typeof CAREER_FACTORS)[number]["key"];

export type CareerWeightValues = Record<CareerFactorKey, number>;

export interface CareerWeights extends CareerWeightValues {
  preferredCompanyTypes: CompanyCategory[];
  customized: boolean;
  version: number | null;
}

export interface CareerWeightsRequest extends CareerWeightValues {
  preferredCompanyTypes: CompanyCategory[];
  version?: number | null;
}

// ------------------------------------------------------------ emails (Phase 2)

export type EmailCategory =
  | "NEW_OPPORTUNITY"
  | "INTERNSHIP"
  | "REGISTRATION_REMINDER"
  | "SHORTLIST"
  | "ONLINE_ASSESSMENT"
  | "INTERVIEW_SCHEDULE"
  | "RESULT"
  | "DEADLINE_CHANGE"
  | "CANCELLATION"
  | "UNRELATED";

export type ProcessingStatus = "SKIPPED" | "PENDING_EXTRACTION" | "EXTRACTED" | "FAILED" | "NEEDS_REVIEW";

export interface PasteEmailRequest {
  subject?: string;
  sender?: string;
  body: string;
  /** The built-in fictional sample: results are flagged as demo data. */
  sample?: boolean;
}

export interface OpportunityRef {
  id: string;
  companyName: string;
  title: string | null;
  created: boolean;
  /** What a follow-up email did to it: "Deadline updated", "Marked cancelled", "Update linked". */
  change: string | null;
}

/** A value the validator dropped or an assumption it made, and why. */
export interface ExtractionIssue {
  opportunityIndex: number;
  field: string;
  code: string;
  message: string;
}

export interface IngestionResult {
  emailId: string;
  status: ProcessingStatus;
  category: EmailCategory | null;
  duplicate: boolean;
  message: string;
  opportunities: OpportunityRef[];
  issues: ExtractionIssue[];
}

// ------------------------------------------------------------ opportunities

export type EmploymentType = "FULL_TIME" | "INTERNSHIP" | "INTERN_PPO";
export type OpportunityStatus = "OPEN" | "CLOSED" | "CANCELLED" | "COMPLETED";

export interface CompanyRef {
  id: string;
  name: string;
  demo: boolean;
}

export interface OpportunitySummary {
  id: string;
  company: CompanyRef;
  title: string | null;
  employmentType: EmploymentType | null;
  ctc: Money | null;
  stipendMonthly: Money | null;
  registrationDeadline: string | null;
  deadlineTimeStated: boolean;
  status: OpportunityStatus;
  demo: boolean;
  createdAt: string;
}

export interface Requirements {
  minCgpa: number | null;
  minClass10Pct: number | null;
  minClass12Pct: number | null;
  maxActiveBacklogs: number | null;
  maxHistoricalBacklogs: number | null;
  allBranches: boolean;
  eligibleBranches: { code: string; name: string }[];
  unmatchedBranches: string[];
  gradYears: number[];
  mandatorySkills: string[];
  preferredSkills: string[];
  extraConditions: string | null;
}

export interface OpportunitySource {
  emailId: string;
  subject: string | null;
  relation: "CREATED" | "DUPLICATE" | "UPDATED_DEADLINE" | "CANCELLED" | "OTHER";
  receivedAt: string;
}

export interface OpportunityDetail extends OpportunitySummary {
  compensationRaw: string | null;
  deadlineTimezoneStated: boolean;
  registrationUrl: string | null;
  bondDetails: string | null;
  requirements: Requirements;
  /** Field name → the exact quote from the email the value was read from. */
  evidence: Record<string, string>;
  /** Fields the email did not state. Shown as "not mentioned", never as 0. */
  unknownFields: string[];
  sources: OpportunitySource[];
  /** Changes made by follow-up emails, oldest first. */
  history: HistoryItem[];
  /** Fields the student corrected; later emails never overwrite them. */
  overriddenFields: string[];
  /** Send back with a correction; a stale version gets 409. */
  version: number;
}

/**
 * A correction (JSON Merge Patch): include only the fields that change; `null` clears one.
 * Money is { amountPaise, currency }; the deadline is ISO-8601 with an offset.
 */
export type OpportunityCorrection = Partial<{
  title: string | null;
  employmentType: EmploymentType | null;
  ctc: Money | null;
  stipendMonthly: Money | null;
  registrationDeadline: string | null;
  registrationUrl: string | null;
  bondDetails: string | null;
  status: OpportunityStatus;
  minCgpa: number | null;
  minClass10Pct: number | null;
  minClass12Pct: number | null;
  maxActiveBacklogs: number | null;
  maxHistoricalBacklogs: number | null;
  allBranches: boolean;
  eligibleBranches: string[];
  gradYears: number[];
  mandatorySkills: string[];
  preferredSkills: string[];
  extraConditions: string | null;
}> & { version: number };

export type HistoryType =
  | "DEADLINE_CHANGED"
  | "CANCELLED"
  | "SHORTLIST_NOTICE"
  | "ASSESSMENT_NOTICE"
  | "INTERVIEW_NOTICE"
  | "RESULT_NOTICE";

export interface HistoryItem {
  type: HistoryType;
  /** For DEADLINE_CHANGED: ISO-8601 instants. */
  oldValue: string | null;
  newValue: string | null;
  emailId: string | null;
  emailSubject: string | null;
  at: string;
}

// ------------------------------------------------------------ eligibility

export type Verdict = "ELIGIBLE" | "NOT_ELIGIBLE" | "UNCERTAIN";
export type RuleOutcome = "PASS" | "FAIL" | "UNKNOWN" | "NOT_STATED";

export interface RuleResult {
  rule: string;
  outcome: RuleOutcome;
  reason: string;
}

export interface EligibilityExplanation {
  opportunityId: string;
  verdict: Verdict;
  rules: RuleResult[];
  computedAt: string;
}

export interface VerdictSummary {
  opportunityId: string;
  verdict: Verdict;
}
