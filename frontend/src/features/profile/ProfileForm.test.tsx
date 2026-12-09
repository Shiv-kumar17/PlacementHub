import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { catalogApi, profileApi } from "../../api/endpoints";
import { ApiError } from "../../api/errors";
import type { Profile } from "../../api/types";
import { renderWithProviders } from "../../test/render";
import { ProfileForm } from "./ProfileForm";

vi.mock("../../api/endpoints", () => ({
  catalogApi: { branches: vi.fn() },
  profileApi: { put: vi.fn() },
  authApi: {},
}));

const existing: Profile = {
  collegeName: "Example Institute of Technology",
  degree: "BTECH",
  branchCode: "CSE",
  branchName: "Computer Science and Engineering",
  specialization: null,
  graduationYear: 2027,
  currentSemester: 7,
  cgpa: 7.42,
  class10Percentage: 88.4,
  class12Percentage: 81,
  diplomaPercentage: null,
  activeBacklogs: 0,
  historicalBacklogs: 1,
  timezone: "Asia/Kolkata",
  version: 3,
  updatedAt: "2026-12-09T10:00:00Z",
};

describe("ProfileForm", () => {
  beforeEach(() => {
    vi.mocked(catalogApi.branches).mockResolvedValue([
      { code: "CSE", name: "Computer Science and Engineering" },
      { code: "ECE", name: "Electronics and Communication Engineering" },
    ]);
  });

  it("sends numbers and the version it was loaded with", async () => {
    vi.mocked(profileApi.put).mockResolvedValue({ ...existing, cgpa: 8.1, version: 4 });
    renderWithProviders(<ProfileForm initial={existing} submitLabel="Save changes" />);
    await screen.findByRole("option", { name: "Electronics and Communication Engineering" });

    const user = userEvent.setup();
    const cgpa = screen.getByLabelText(/CGPA/);
    await user.clear(cgpa);
    await user.type(cgpa, "8.1");
    await user.click(screen.getByRole("button", { name: "Save changes" }));

    expect(profileApi.put).toHaveBeenCalledWith(
      expect.objectContaining({ cgpa: 8.1, class12Percentage: 81, diplomaPercentage: null, version: 3 }),
    );
    expect(await screen.findByText("Academic details saved.")).toBeInTheDocument();
  });

  it("shows the server's field errors next to the right inputs", async () => {
    vi.mocked(profileApi.put).mockRejectedValue(
      new ApiError({
        status: 400,
        detail: "One or more fields are invalid.",
        fieldErrors: {
          historicalBacklogs: "cannot be less than your active backlogs",
          graduationYear: "must be between 2016 and 2032",
        },
      }),
    );
    renderWithProviders(<ProfileForm initial={existing} submitLabel="Save changes" />);
    await screen.findByRole("option", { name: "Computer Science and Engineering" });
    await userEvent.setup().click(screen.getByRole("button", { name: "Save changes" }));

    const backlogs = screen.getByLabelText(/Total backlogs ever/);
    expect(await screen.findByText("cannot be less than your active backlogs")).toBeInTheDocument();
    expect(backlogs).toHaveAttribute("aria-invalid", "true");
    expect(backlogs).toHaveAccessibleDescription("cannot be less than your active backlogs");
    expect(screen.getByLabelText(/Graduation year/)).toHaveAttribute("aria-invalid", "true");
    expect(screen.getByRole("alert")).toHaveTextContent("Please fix the highlighted fields");
  });

  it("explains a version conflict instead of overwriting", async () => {
    vi.mocked(profileApi.put).mockRejectedValue(new ApiError({ status: 409, detail: "changed elsewhere" }));
    renderWithProviders(<ProfileForm initial={existing} submitLabel="Save changes" />);
    await screen.findByRole("option", { name: "Computer Science and Engineering" });
    await userEvent.setup().click(screen.getByRole("button", { name: "Save changes" }));
    expect(await screen.findByText("This was changed somewhere else")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Load latest" })).toBeInTheDocument();
  });
});
