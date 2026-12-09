import { useState, type FormEvent } from "react";
import { Link, useNavigate, useSearchParams } from "react-router";
import { toApiError } from "../../api/errors";
import { useLogin } from "../../api/queries";
import { Alert } from "../../components/ui/Alert";
import { Button } from "../../components/ui/Button";
import { TextField } from "../../components/ui/Field";
import { safeRedirectPath } from "../../lib/format";
import { AuthLayout } from "./AuthLayout";
import { PasswordField } from "./PasswordField";

export function LoginPage() {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const login = useLogin();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const error = login.error ? toApiError(login.error) : null;

  const submit = (event: FormEvent) => {
    event.preventDefault();
    login.mutate(
      { email, password },
      { onSuccess: () => navigate(safeRedirectPath(params.get("next")), { replace: true }) },
    );
  };

  return (
    <AuthLayout
      title="Welcome back"
      subtitle={
        <>
          New to PlacementHub?{" "}
          <Link to="/register" className="font-medium text-brand-600 hover:underline dark:text-brand-400">
            Create an account
          </Link>
        </>
      }
    >
      <form onSubmit={submit} className="space-y-5">
        {error && (
          <Alert tone="error">
            {error.status === 429 ? "Too many sign-in attempts. Please wait a minute and try again." : error.message}
          </Alert>
        )}
        <TextField
          label="Email"
          type="email"
          autoComplete="email"
          required
          maxLength={254}
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          error={error?.fieldErrors.email}
        />
        <PasswordField
          label="Password"
          value={password}
          onChange={setPassword}
          autoComplete="current-password"
          error={error?.fieldErrors.password}
        />
        <Button type="submit" className="w-full" loading={login.isPending}>
          Sign in
        </Button>
      </form>
    </AuthLayout>
  );
}
