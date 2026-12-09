import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router";
import { toApiError } from "../../api/errors";
import { useRegister } from "../../api/queries";
import { Alert } from "../../components/ui/Alert";
import { Button } from "../../components/ui/Button";
import { TextField } from "../../components/ui/Field";
import { AuthLayout } from "./AuthLayout";
import { PasswordField } from "./PasswordField";

export function RegisterPage() {
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const register = useRegister();
  const navigate = useNavigate();
  const error = register.error ? toApiError(register.error) : null;

  const submit = (event: FormEvent) => {
    event.preventDefault();
    register.mutate({ fullName, email, password }, { onSuccess: () => navigate("/onboarding", { replace: true }) });
  };

  return (
    <AuthLayout
      title="Create your account"
      subtitle={
        <>
          Already registered?{" "}
          <Link to="/login" className="font-medium text-brand-600 hover:underline dark:text-brand-400">
            Sign in
          </Link>
        </>
      }
    >
      <form onSubmit={submit} className="space-y-5">
        {error && !error.isValidation && <Alert tone="error">{error.message}</Alert>}
        <TextField
          label="Full name"
          autoComplete="name"
          required
          maxLength={120}
          value={fullName}
          onChange={(e) => setFullName(e.target.value)}
          error={error?.fieldErrors.fullName}
        />
        <TextField
          label="Email"
          type="email"
          autoComplete="email"
          required
          maxLength={254}
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          error={error?.fieldErrors.email}
          hint="Use your college email if you plan to connect it later."
        />
        <PasswordField
          label="Password"
          value={password}
          onChange={setPassword}
          autoComplete="new-password"
          minLength={10}
          error={error?.fieldErrors.password}
          hint="At least 10 characters. A short phrase is easier to remember and harder to guess."
        />
        <Button type="submit" className="w-full" loading={register.isPending}>
          Create account
        </Button>
        <p className="text-center text-xs text-slate-500 dark:text-slate-400">
          PlacementHub is a student project in active development. Demo data is always labelled as such.
        </p>
      </form>
    </AuthLayout>
  );
}
