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
