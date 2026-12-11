import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { emailsApi } from "../api/endpoints";
import { renderRoutes } from "../test/render";
import { AddEmailPage } from "./AddEmailPage";

vi.mock("../api/endpoints", () => ({
  emailsApi: { paste: vi.fn() },
  opportunitiesApi: {},
  authApi: {},
  profileApi: {},
  catalogApi: {},
}));

const routes = [
  { path: "/app/opportunities/new", element: <AddEmailPage /> },
  { path: "/app/opportunities/:id", element: <p>detail page</p> },
];

describe("AddEmailPage", () => {
  it("sends the pasted text and links to the opportunity it created", async () => {
    vi.mocked(emailsApi.paste).mockResolvedValue({
      emailId: "E1",
      status: "EXTRACTED",
      category: "NEW_OPPORTUNITY",
      duplicate: false,
      message: "Found 1 new opportunity.",
      opportunities: [{ id: "O1", companyName: "Nimbus Analytics", title: "Software Engineer", created: true, change: null }],
      issues: [{ opportunityIndex: 0, field: "registrationDeadline", code: "ASSUMED", message: "No time zone was stated." }],
    });
    renderRoutes(routes, "/app/opportunities/new");
    const user = userEvent.setup();

    await user.type(screen.getByLabelText(/^Email text/), "Nimbus Analytics is hiring. CTC: 12 LPA");
    await user.click(screen.getByRole("button", { name: "Read email" }));

    expect(emailsApi.paste).toHaveBeenCalledWith({ subject: undefined, body: "Nimbus Analytics is hiring. CTC: 12 LPA", sample: false });
    expect(await screen.findByText("Found 1 new opportunity.")).toBeInTheDocument();
    expect(screen.getByText(/No time zone was stated/)).toBeInTheDocument();
    await user.click(screen.getByRole("link", { name: /Nimbus Analytics/ }));
    expect(await screen.findByText("detail page")).toBeInTheDocument();
  });

  it("flags the built-in sample as demo data, and stops flagging once the text is edited", async () => {
    vi.mocked(emailsApi.paste).mockResolvedValue({
      emailId: "E2", status: "EXTRACTED", category: "NEW_OPPORTUNITY", duplicate: false,
      message: "Found 1 new opportunity.", opportunities: [], issues: [],
    });
    renderRoutes(routes, "/app/opportunities/new");
    const user = userEvent.setup();

    await user.click(screen.getByRole("button", { name: "Try a sample email" }));
    expect(screen.getByText(/fictional sample/)).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Read email" }));
    expect(vi.mocked(emailsApi.paste).mock.lastCall?.[0]).toMatchObject({ sample: true });

    await user.type(screen.getByLabelText(/^Email text/), " edited");
    await user.click(screen.getByRole("button", { name: "Read email" }));
    expect(vi.mocked(emailsApi.paste).mock.lastCall?.[0]).toMatchObject({ sample: false });
  });
});
