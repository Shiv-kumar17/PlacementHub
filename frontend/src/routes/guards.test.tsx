import { screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { authApi, profileApi } from "../api/endpoints";
import type { CurrentUser, Profile } from "../api/types";
import { renderRoutes } from "../test/render";
import { RedirectIfSignedIn, RequireAuth, RequireProfile } from "./guards";

vi.mock("../api/endpoints", () => ({
  authApi: { me: vi.fn() },
  profileApi: { get: vi.fn() },
  catalogApi: {},
}));

const asha: CurrentUser = { id: "01J", email: "asha@example.edu", fullName: "Asha Sharma", role: "STUDENT", emailVerified: false };

const routes = [
  { path: "/login", element: <p>login page</p> },
  { path: "/onboarding", element: <p>onboarding page</p> },
  {
    element: <RedirectIfSignedIn />,
    children: [{ path: "/register", element: <p>register page</p> }],
  },
  {
    element: <RequireAuth />,
    children: [
      {
        element: <RequireProfile />,
        children: [{ path: "/app/profile", element: <p>profile page</p> }],
      },
    ],
  },
];

describe("route guards", () => {
  beforeEach(() => {
    vi.mocked(profileApi.get).mockResolvedValue({ version: 0 } as Profile);
  });

  it("sends signed-out visitors to login, remembering where they were going", async () => {
    vi.mocked(authApi.me).mockResolvedValue(null);
    const { router } = renderRoutes(routes, "/app/profile?tab=skills");
    expect(await screen.findByText("login page")).toBeInTheDocument();
    expect(router.state.location.search).toBe(`?next=${encodeURIComponent("/app/profile?tab=skills")}`);
  });

  it("sends signed-in students without a profile to onboarding", async () => {
    vi.mocked(authApi.me).mockResolvedValue(asha);
    vi.mocked(profileApi.get).mockResolvedValue(null);
    renderRoutes(routes, "/app/profile");
    expect(await screen.findByText("onboarding page")).toBeInTheDocument();
  });

  it("shows the page when signed in with a profile", async () => {
    vi.mocked(authApi.me).mockResolvedValue(asha);
    renderRoutes(routes, "/app/profile");
    expect(await screen.findByText("profile page")).toBeInTheDocument();
  });

  it("redirects signed-in users away from register, ignoring unsafe ?next values", async () => {
    vi.mocked(authApi.me).mockResolvedValue(asha);
    const { router } = renderRoutes([...routes, { path: "/app", element: <p>app home</p> }],
      `/register?next=${encodeURIComponent("//evil.example")}`);
    expect(await screen.findByText("app home")).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/app");
  });
});
