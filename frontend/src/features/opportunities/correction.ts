import type { EmploymentType, OpportunityCorrection, OpportunityDetail, OpportunityStatus } from "../../api/types";
import { lpaToPaise, numberToInput, paiseToLpa, parseNumberInput } from "../../lib/format";

// Pure helpers for the correction form (kept out of the component file for fast refresh).

export interface FormState {
  title: string;
  employmentType: EmploymentType | "";
  status: OpportunityStatus;
  ctcLpa: string;
  stipendRupees: string;
  deadline: string; // "YYYY-MM-DDTHH:mm" in IST
  registrationUrl: string;
  bondDetails: string;
  minCgpa: string;
  minClass10Pct: string;
  minClass12Pct: string;
  maxActiveBacklogs: string;
  maxHistoricalBacklogs: string;
  allBranches: boolean;
  branches: string[];
  gradYears: string;
  mandatorySkills: string[];
  preferredSkills: string[];
  extraConditions: string;
}

/** ISO instant → "YYYY-MM-DDTHH:mm" in India time, for a datetime-local input. */
export function toIstInput(iso: string | null): string {
  if (!iso) return "";
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Kolkata",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).formatToParts(new Date(iso));
  const get = (type: string) => parts.find((p) => p.type === type)?.value ?? "";
  return `${get("year")}-${get("month")}-${get("day")}T${get("hour")}:${get("minute")}`;
}

export function toState(o: OpportunityDetail): FormState {
  const r = o.requirements;
  return {
    title: o.title ?? "",
    employmentType: o.employmentType ?? "",
    status: o.status,
    ctcLpa: o.ctc ? String(paiseToLpa(o.ctc.amountPaise)) : "",
    stipendRupees: o.stipendMonthly ? String(o.stipendMonthly.amountPaise / 100) : "",
    deadline: toIstInput(o.registrationDeadline),
    registrationUrl: o.registrationUrl ?? "",
    bondDetails: o.bondDetails ?? "",
    minCgpa: numberToInput(r.minCgpa),
    minClass10Pct: numberToInput(r.minClass10Pct),
    minClass12Pct: numberToInput(r.minClass12Pct),
    maxActiveBacklogs: numberToInput(r.maxActiveBacklogs),
    maxHistoricalBacklogs: numberToInput(r.maxHistoricalBacklogs),
    allBranches: r.allBranches,
    branches: r.eligibleBranches.map((b) => b.code),
    gradYears: r.gradYears.join(", "),
    mandatorySkills: r.mandatorySkills,
    preferredSkills: r.preferredSkills,
    extraConditions: r.extraConditions ?? "",
  };
}

const textOrNull = (s: string) => (s.trim() === "" ? null : s.trim());
const sameList = (a: readonly (string | number)[], b: readonly (string | number)[]) =>
  a.length === b.length && [...a].sort().every((v, i) => v === [...b].sort()[i]);

/** Only the fields that differ from what was loaded (a JSON Merge Patch). */
export function buildCorrection(before: FormState, now: FormState, version: number): OpportunityCorrection {
  const patch: OpportunityCorrection = { version };
  if (now.title !== before.title) patch.title = textOrNull(now.title);
  if (now.employmentType !== before.employmentType) patch.employmentType = now.employmentType || null;
  if (now.status !== before.status) patch.status = now.status;
  if (now.ctcLpa !== before.ctcLpa) {
    const lpa = parseNumberInput(now.ctcLpa);
    patch.ctc = lpa === null ? null : { amountPaise: lpaToPaise(lpa), currency: "INR" };
  }
  if (now.stipendRupees !== before.stipendRupees) {
    const rupees = parseNumberInput(now.stipendRupees);
    patch.stipendMonthly = rupees === null ? null : { amountPaise: Math.round(rupees * 100), currency: "INR" };
  }
  if (now.deadline !== before.deadline) patch.registrationDeadline = now.deadline ? `${now.deadline}:00+05:30` : null;
  if (now.registrationUrl !== before.registrationUrl) patch.registrationUrl = textOrNull(now.registrationUrl);
  if (now.bondDetails !== before.bondDetails) patch.bondDetails = textOrNull(now.bondDetails);
  for (const key of ["minCgpa", "minClass10Pct", "minClass12Pct", "maxActiveBacklogs", "maxHistoricalBacklogs"] as const) {
    if (now[key] !== before[key]) patch[key] = parseNumberInput(now[key]);
  }
  if (now.allBranches !== before.allBranches) patch.allBranches = now.allBranches;
  if (!sameList(now.branches, before.branches)) patch.eligibleBranches = now.branches;
  if (now.gradYears !== before.gradYears) {
    patch.gradYears = now.gradYears.split(/[\s,/]+/).filter(Boolean).map(Number);
  }
  if (!sameList(now.mandatorySkills, before.mandatorySkills)) patch.mandatorySkills = now.mandatorySkills;
  if (!sameList(now.preferredSkills, before.preferredSkills)) patch.preferredSkills = now.preferredSkills;
  if (now.extraConditions !== before.extraConditions) patch.extraConditions = textOrNull(now.extraConditions);
  return patch;
}
