import { describe, expect, it } from "vitest";
import type { OpportunityDetail } from "../../api/types";
import { buildCorrection, toIstInput, toState } from "./correction";

const detail = {
  title: "Software Engineer",
  employmentType: "FULL_TIME",
  status: "OPEN",
  ctc: { amountPaise: 120_000_000, currency: "INR" },
  stipendMonthly: null,
  registrationDeadline: "2026-12-15T12:30:00Z",
  registrationUrl: "https://forms.example.test/nimbus",
  bondDetails: null,
  requirements: {
    minCgpa: 7,
    minClass10Pct: 60,
    minClass12Pct: 60,
    maxActiveBacklogs: 0,
    maxHistoricalBacklogs: null,
    allBranches: false,
    eligibleBranches: [{ code: "CSE", name: "CSE" }, { code: "IT", name: "IT" }],
    unmatchedBranches: [],
    gradYears: [2027],
    mandatorySkills: ["Java"],
    preferredSkills: [],
    extraConditions: null,
  },
} as unknown as OpportunityDetail;

describe("correction form helpers", () => {
  it("shows deadlines in India time", () => {
    expect(toIstInput("2026-12-15T12:30:00Z")).toBe("2026-12-15T18:00");
    expect(toIstInput(null)).toBe("");
  });

  it("sends only what changed, plus the version", () => {
    const before = toState(detail);
    expect(buildCorrection(before, before, 4)).toEqual({ version: 4 });
    expect(buildCorrection(before, { ...before, minCgpa: "7.5", branches: ["IT", "CSE"] }, 4)).toEqual({
      version: 4,
      minCgpa: 7.5, // reordering the same branches is not a change
    });
  });

  it("clears fields with null and converts money and dates", () => {
    const before = toState(detail);
    const patch = buildCorrection(
      before,
      { ...before, registrationUrl: "  ", ctcLpa: "8.5", stipendRupees: "25000", deadline: "2026-12-20T17:00", gradYears: "2027, 2028" },
      1,
    );
    expect(patch).toEqual({
      version: 1,
      registrationUrl: null,
      ctc: { amountPaise: 85_000_000, currency: "INR" },
      stipendMonthly: { amountPaise: 2_500_000, currency: "INR" },
      registrationDeadline: "2026-12-20T17:00:00+05:30",
      gradYears: [2027, 2028],
    });
  });
});
