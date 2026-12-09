import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { ensureCsrfToken } from "../../api/client";
import { authApi } from "../../api/endpoints";
import { ApiError } from "../../api/errors";
import { renderRoutes } from "../../test/render";
import { LoginPage } from "./LoginPage";

vi.mock("../../api/endpoints", () => ({ authApi: { login: vi.fn(), me: vi.fn() }, profileApi: {}, catalogApi: {} }));
vi.mock("../../api/client", () => ({ ensureCsrfToken: vi.fn().mockResolvedValue(undefined), api: {} }));

const routes = [
  { path: "/login", element: <LoginPage /> },
  { path: "/app/profile", element: <p>profile page</p> },
  { path: "/app", element: <p>app home</p> },
];

async function signIn(password = "correct horse battery") {
  const user = userEvent.setup();
  await user.type(screen.getByLabelText(/^Email/), "asha@example.edu");
  await user.type(screen.getByLabelText(/^Password/), password);
  await user.click(screen.getByRole("button", { name: "Sign in" }));
}

describe("LoginPage", () => {
  it("shows the server's generic message for wrong credentials", async () => {
    vi.mocked(authApi.login).mockRejectedValue(
      new ApiError({ status: 401, detail: "Invalid email or password." }),
    );
    renderRoutes(routes, "/login");
    await signIn("wrong-password");
    expect(await screen.findByRole("alert")).toHaveTextContent("Invalid email or password.");
  });

  it("explains rate limiting in plain words", async () => {
    vi.mocked(authApi.login).mockRejectedValue(new ApiError({ status: 429, detail: "Too many requests." }));
    renderRoutes(routes, "/login");
    await signIn();
    expect(await screen.findByRole("alert")).toHaveTextContent(/wait a minute/i);
  });

  it("refreshes the CSRF token and continues to the requested page after signing in", async () => {
    vi.mocked(authApi.login).mockResolvedValue({
      id: "01J",
      email: "asha@example.edu",
      fullName: "Asha Sharma",
      role: "STUDENT",
      emailVerified: false,
    });
    renderRoutes(routes, `/login?next=${encodeURIComponent("/app/profile")}`);
    await signIn();
    expect(await screen.findByText("profile page")).toBeInTheDocument();
    expect(ensureCsrfToken).toHaveBeenCalledWith(true);
  });
});
