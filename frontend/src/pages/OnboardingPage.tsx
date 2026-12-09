import { Check } from "lucide-react";
import { useState } from "react";
import { useNavigate } from "react-router";
import { useCurrentUser, usePreferences, useProfile, useStudentSkills } from "../api/queries";
import { Logo } from "../components/Logo";
import { ThemeToggle } from "../components/layout/ThemeToggle";
import { Alert } from "../components/ui/Alert";
import { Button } from "../components/ui/Button";
import { Card, CardBody, CardHeader } from "../components/ui/Card";
import { FormSkeleton } from "../components/ui/Skeleton";
import { PreferencesForm } from "../features/profile/PreferencesForm";
import { ProfileForm } from "../features/profile/ProfileForm";
import { SkillsEditor } from "../features/profile/SkillsEditor";
import { cn } from "../lib/cn";

const STEPS = [
  { title: "Academics", description: "The details companies use to decide eligibility." },
  { title: "Skills", description: "Rate what you know, so we can match you to job requirements." },
  { title: "Preferences", description: "Roles, cities and pay you are aiming for." },
] as const;

/**
 * Three-step setup. Only academics is required (it is what eligibility needs); skills and
 * preferences can be skipped and completed later from the Profile page.
 * Gmail connection joins as a fourth step in Phase 2.
 */
export function OnboardingPage() {
  const [step, setStep] = useState(0);
  const navigate = useNavigate();
  const { data: user } = useCurrentUser();
  const profile = useProfile();
  const skills = useStudentSkills();
  const preferences = usePreferences();

  const finish = () => navigate("/app", { replace: true });
  const skip = (
    <Button variant="ghost" onClick={() => (step < STEPS.length - 1 ? setStep(step + 1) : finish())}>
      Skip for now
    </Button>
  );
  const current = STEPS[step] ?? STEPS[0];

  return (
    <div className="min-h-dvh">
      <header className="border-b border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900">
        <div className="mx-auto flex h-16 max-w-3xl items-center justify-between px-4">
          <Logo />
          <ThemeToggle />
        </div>
      </header>

      <main className="mx-auto max-w-3xl px-4 py-8">
        <h1 className="text-2xl font-semibold tracking-tight text-slate-900 dark:text-white">
          Welcome{user ? `, ${user.fullName.split(" ")[0]}` : ""}. Let's set up your profile.
        </h1>
        <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
          Takes about five minutes. You can change everything later.
        </p>

        <ol className="mt-8 flex items-center gap-2" aria-label="Setup progress">
          {STEPS.map((s, index) => {
            const done = index < step;
            const active = index === step;
            return (
              <li key={s.title} className="flex flex-1 items-center gap-2" aria-current={active ? "step" : undefined}>
                <span
                  className={cn(
                    "grid size-8 shrink-0 place-items-center rounded-full text-sm font-semibold",
                    done && "bg-brand-600 text-white",
                    active && "bg-brand-100 text-brand-700 ring-2 ring-brand-600 dark:bg-brand-950 dark:text-brand-200",
                    !done && !active && "bg-slate-200 text-slate-500 dark:bg-slate-800",
                  )}
                >
                  {done ? <Check className="size-4" aria-label="Completed" /> : index + 1}
                </span>
                <span className={cn("hidden text-sm font-medium sm:block", active ? "text-slate-900 dark:text-white" : "text-slate-500")}>
                  {s.title}
                </span>
                {index < STEPS.length - 1 && <span className="h-px flex-1 bg-slate-200 dark:bg-slate-800" aria-hidden="true" />}
              </li>
            );
          })}
        </ol>

        <Card className="mt-6">
          <CardHeader title={current.title} description={current.description} />
          <CardBody className="py-6">
            {step === 0 &&
              (profile.isPending ? (
                <FormSkeleton rows={6} />
              ) : profile.isError ? (
                <Alert tone="error">{profile.error.message}</Alert>
              ) : (
                <ProfileForm
                  key={profile.data?.version ?? "new"}
                  initial={profile.data ?? null}
                  submitLabel="Save and continue"
                  onSaved={() => setStep(1)}
                />
              ))}

            {step === 1 &&
              (skills.isPending ? (
                <FormSkeleton rows={3} />
              ) : skills.isError ? (
                <Alert tone="error">{skills.error.message}</Alert>
              ) : (
                <SkillsEditor
                  initial={skills.data}
                  submitLabel="Save and continue"
                  onSaved={() => setStep(2)}
                  secondaryAction={skip}
                />
              ))}

            {step === 2 &&
              (preferences.isPending ? (
                <FormSkeleton rows={4} />
              ) : preferences.isError ? (
                <Alert tone="error">{preferences.error.message}</Alert>
              ) : (
                <PreferencesForm
                  initial={preferences.data}
                  submitLabel="Finish setup"
                  onSaved={finish}
                  secondaryAction={skip}
                />
              ))}
          </CardBody>
        </Card>

        {step > 0 && (
          <button
            type="button"
            onClick={() => setStep(step - 1)}
            className="mt-4 text-sm font-medium text-slate-500 hover:text-slate-800 dark:hover:text-slate-200"
          >
            ← Back to {STEPS[step - 1]?.title.toLowerCase()}
          </button>
        )}
      </main>
    </div>
  );
}
