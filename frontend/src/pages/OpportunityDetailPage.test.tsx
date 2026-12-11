import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { opportunitiesApi } from "../api/endpoints";
import type { OpportunityDetail } from "../api/types";
import { renderRoutes } from "../test/render";
import { OpportunityDetailPage } from "./OpportunityDetailPage";

vi.mock("../api/endpoints", () => ({
  opportunitiesApi: { get: vi.fn(), eligibility: vi.fn(), correct: vi.fn() },
  emailsApi: {},
  authApi: {},
  profileApi: {},
  catalogApi: { branches: vi.fn().mockResolvedValue([{ code: "CSE", name: "Computer Science and Engineering" }]) },
}));

const detail: OpportunityDetail = {
  id: "O1",
  company: { id: "C1", name: "Nimbus Analytics", demo: false },
  title: "Software Engineer",
  employmentType: "FULL_TIME",
  ctc: { amountPaise: 120_000_000, currency: "INR" },
  stipendMonthly: null,
  compensationRaw: "CTC: 12 LPA",
  registrationDeadline: "2026-12-15T12:30:00Z",
  deadlineTimeStated: true,
  deadlineTimezoneStated: true,
  registrationUrl: "https://forms.example.test/nimbus",
  bondDetails: null,
  status: "OPEN",
  demo: false,
  createdAt: "2026-12-09T10:00:00Z",
  requirements: {
    minCgpa: 7,
    minClass10Pct: null,
    minClass12Pct: null,
    maxActiveBacklogs: 0,
    maxHistoricalBacklogs: null,
    allBranches: false,
    eligibleBranches: [{ code: "CSE", name: "Computer Science and Engineering" }],
    unmatchedBranches: [],
    gradYears: [2027],
    mandatorySkills: ["Java"],
    preferredSkills: [],
    extraConditions: null,
  },
  evidence: { minCgpa: "Minimum CGPA: 7.0 and above" },
  unknownFields: ["minClass10Pct", "minClass12Pct", "maxHistoricalBacklogs"],
  sources: [{ emailId: "E1", subject: "Campus Drive: Nimbus Analytics", relation: "CREATED", receivedAt: "2026-12-09T10:00:00Z" }],
  history: [],
  overriddenFields: [],
  version: 0,
};

describe("OpportunityDetailPage", () => {
  it("explains the verdict rule by rule and shows where each value came from", async () => {
    vi.mocked(opportunitiesApi.get).mockResolvedValue(detail);
    vi.mocked(opportunitiesApi.eligibility).mockResolvedValue({
      opportunityId: "O1",
      verdict: "UNCERTAIN",
      computedAt: "2026-12-09T10:00:00Z",
      rules: [
        { rule: "MIN_CGPA", outcome: "PASS", reason: "Your CGPA 7.42 meets the minimum of 7.00." },
        { rule: "MANDATORY_SKILLS", outcome: "UNKNOWN", reason: "Not on your profile: Java. Add them if you know them." },
      ],
    });
    renderRoutes([{ path: "/app/opportunities/:id", element: <OpportunityDetailPage /> }], "/app/opportunities/O1");

    expect(await screen.findByRole("heading", { name: "Nimbus Analytics" })).toBeInTheDocument();
    expect(await screen.findByText("Your CGPA 7.42 meets the minimum of 7.00.")).toBeInTheDocument();
    expect(screen.getAllByText("Check details").length).toBeGreaterThan(0);
    expect(screen.getByText("7.00 or above")).toBeInTheDocument();
    expect(screen.getByText("Minimum CGPA: 7.0 and above")).toBeInTheDocument();
    // Unstated criteria say so instead of showing 0.
    expect(screen.getAllByText("Not mentioned").length).toBeGreaterThanOrEqual(3);
  });

  it("asks before opening a registration link from an email", async () => {
    vi.mocked(opportunitiesApi.get).mockResolvedValue(detail);
    vi.mocked(opportunitiesApi.eligibility).mockResolvedValue(null);
    renderRoutes([{ path: "/app/opportunities/:id", element: <OpportunityDetailPage /> }], "/app/opportunities/O1");
    const user = userEvent.setup();

    await user.click(await screen.findByRole("button", { name: "Open registration link" }));
    const link = screen.getByRole("link", { name: "Open link" });
    expect(link).toHaveAttribute("href", "https://forms.example.test/nimbus");
    expect(link).toHaveAttribute("rel", expect.stringContaining("noopener"));
    expect(screen.getByText("forms.example.test")).toBeInTheDocument();
  });

  it("shows a cancelled drive and where its deadline changed from", async () => {
    vi.mocked(opportunitiesApi.get).mockResolvedValue({
      ...detail,
      status: "CANCELLED",
      registrationDeadline: "2026-12-22T11:30:00Z",
      history: [
        {
          type: "DEADLINE_CHANGED",
          oldValue: "2026-12-15T12:30:00Z",
          newValue: "2026-12-22T11:30:00Z",
          emailId: "E2",
          emailSubject: "Deadline extended",
          at: "2026-12-10T10:00:00Z",
        },
        { type: "CANCELLED", oldValue: "OPEN", newValue: "CANCELLED", emailId: "E3", emailSubject: "Drive cancelled", at: "2026-12-11T10:00:00Z" },
      ],
    });
    vi.mocked(opportunitiesApi.eligibility).mockResolvedValue(null);
    renderRoutes([{ path: "/app/opportunities/:id", element: <OpportunityDetailPage /> }], "/app/opportunities/O1");

    expect(await screen.findByText("This drive was cancelled")).toBeInTheDocument();
    expect(screen.getByText('From the email "Drive cancelled".')).toBeInTheDocument();
    expect(screen.getByText(/Changed from 15 Dec 2026/)).toBeInTheDocument();
    expect(screen.getByText("Deadline changed")).toBeInTheDocument();
    expect(screen.getByText("Drive cancelled")).toBeInTheDocument();
  });

  it("saves a correction with only the changed field and marks it as edited", async () => {
    vi.mocked(opportunitiesApi.get).mockResolvedValue({ ...detail, version: 3 });
    vi.mocked(opportunitiesApi.eligibility).mockResolvedValue(null);
    vi.mocked(opportunitiesApi.correct).mockResolvedValue({
      ...detail,
      version: 4,
      requirements: { ...detail.requirements, minCgpa: 7.5 },
      overriddenFields: ["minCgpa"],
    });
    renderRoutes([{ path: "/app/opportunities/:id", element: <OpportunityDetailPage /> }], "/app/opportunities/O1");
    const user = userEvent.setup();

    await user.click(await screen.findByRole("button", { name: "Edit details" }));
    const cgpa = screen.getByLabelText(/Minimum CGPA/);
    await user.clear(cgpa);
    await user.type(cgpa, "7.5");
    await user.click(screen.getByRole("button", { name: "Save corrections" }));

    expect(opportunitiesApi.correct).toHaveBeenCalledWith("O1", { version: 3, minCgpa: 7.5 });
    expect(await screen.findByText("7.50 or above")).toBeInTheDocument();
    expect(screen.getByText("Edited by you")).toBeInTheDocument();
    expect(screen.getByText("What the email said")).toBeInTheDocument();
  });
});
