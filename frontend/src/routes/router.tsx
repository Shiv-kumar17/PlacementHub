import { createBrowserRouter } from "react-router";
import { AppShell } from "../components/layout/AppShell";
import { LoginPage } from "../pages/auth/LoginPage";
import { RegisterPage } from "../pages/auth/RegisterPage";
import { DashboardPage } from "../pages/DashboardPage";
import { LandingPage } from "../pages/LandingPage";
import { NotFoundPage } from "../pages/NotFoundPage";
import { OnboardingPage } from "../pages/OnboardingPage";
import { AddEmailPage } from "../pages/AddEmailPage";
import { OpportunitiesPage } from "../pages/OpportunitiesPage";
import { OpportunityDetailPage } from "../pages/OpportunityDetailPage";
import { ProfilePage } from "../pages/ProfilePage";
import { SettingsPage } from "../pages/SettingsPage";
import { RedirectIfSignedIn, RequireAuth, RequireProfile } from "./guards";

export const routes = [
  { path: "/", element: <LandingPage /> },
  {
    element: <RedirectIfSignedIn />,
    children: [
      { path: "/login", element: <LoginPage /> },
      { path: "/register", element: <RegisterPage /> },
    ],
  },
  {
    element: <RequireAuth />,
    children: [
      { path: "/onboarding", element: <OnboardingPage /> },
      {
        element: <RequireProfile />,
        children: [
          {
            path: "/app",
            element: <AppShell />,
            children: [
              { index: true, element: <DashboardPage /> },
              { path: "opportunities", element: <OpportunitiesPage /> },
              { path: "opportunities/new", element: <AddEmailPage /> },
              { path: "opportunities/:id", element: <OpportunityDetailPage /> },
              { path: "profile", element: <ProfilePage /> },
              { path: "settings", element: <SettingsPage /> },
            ],
          },
        ],
      },
    ],
  },
  { path: "*", element: <NotFoundPage /> },
];

export const router = createBrowserRouter(routes);
