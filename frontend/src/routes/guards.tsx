import { Navigate, Outlet, useLocation, useSearchParams } from "react-router";
import { useCurrentUser, useProfile } from "../api/queries";
import { Alert } from "../components/ui/Alert";
import { FullPageSpinner } from "../components/ui/Spinner";
import { safeRedirectPath } from "../lib/format";

/**
 * Pages behind sign-in. This is a UX guard only: the backend enforces access on every
 * request, so hiding a page here is never what keeps data safe.
 */
export function RequireAuth() {
  const { data: user, isPending, isError, error } = useCurrentUser();
  const location = useLocation();

  if (isPending) return <FullPageSpinner label="Checking your session" />;
  if (isError) {
    return (
      <div className="mx-auto mt-24 max-w-md px-4">
        <Alert tone="error" title="Can't load your session">
          {error.message}
        </Alert>
      </div>
    );
  }
  if (!user) {
    const next = encodeURIComponent(location.pathname + location.search);
    return <Navigate to={`/login?next=${next}`} replace />;
  }
  return <Outlet />;
}

/** App pages need an academic profile first; without one, send the student to onboarding. */
export function RequireProfile() {
  const { data: profile, isPending, isError, error } = useProfile();
  if (isPending) return <FullPageSpinner label="Loading your profile" />;
  if (isError) {
    return (
      <div className="mx-auto mt-24 max-w-md px-4">
        <Alert tone="error" title="Can't load your profile">
          {error.message}
        </Alert>
      </div>
    );
  }
  if (!profile) return <Navigate to="/onboarding" replace />;
  return <Outlet />;
}

/** Login/register pages: already signed-in users go straight to where they were heading. */
export function RedirectIfSignedIn() {
  const { data: user, isPending } = useCurrentUser();
  const [params] = useSearchParams();
  if (isPending) return <FullPageSpinner />;
  if (user) return <Navigate to={safeRedirectPath(params.get("next"))} replace />;
  return <Outlet />;
}
