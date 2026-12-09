import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { RequireAuth } from "../routes/guards";
import { renderRoutes } from "../test/render";
import { authApi, profileApi } from "./endpoints";
import { ApiError } from "./errors";
import { useSaveCareerWeights } from "./queries";
import { createQueryClient } from "./queryClient";

vi.mock("./endpoints", () => ({
  authApi: { me: vi.fn() },
  profileApi: { putWeights: vi.fn() },
  catalogApi: {},
}));

function SaveButton() {
  const save = useSaveCareerWeights();
  return (
    <button type="button" onClick={() => save.mutate({} as never)}>
      save
    </button>
  );
}

describe("expired session", () => {
  it("sends the student to login, remembering the page, when a save returns 401", async () => {
    vi.mocked(authApi.me).mockResolvedValue({
      id: "01J",
      email: "asha@example.edu",
      fullName: "Asha Sharma",
      role: "STUDENT",
      emailVerified: false,
    });
    vi.mocked(profileApi.putWeights).mockRejectedValue(new ApiError({ status: 401, detail: "Sign in first." }));

    const { router } = renderRoutes(
      [
        { path: "/login", element: <p>login page</p> },
        { element: <RequireAuth />, children: [{ path: "/app/profile", element: <SaveButton /> }] },
      ],
      "/app/profile?tab=priorities",
      createQueryClient(),
    );

    await userEvent.setup().click(await screen.findByRole("button", { name: "save" }));

    expect(await screen.findByText("login page")).toBeInTheDocument();
    expect(router.state.location.search).toBe(`?next=${encodeURIComponent("/app/profile?tab=priorities")}`);
  });
});
