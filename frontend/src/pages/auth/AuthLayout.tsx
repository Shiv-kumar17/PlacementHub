import { CheckCircle2 } from "lucide-react";
import type { ReactNode } from "react";
import { Link } from "react-router";
import { Logo } from "../../components/Logo";
import { ThemeToggle } from "../../components/layout/ThemeToggle";

const points = [
  "Read-only access to your college inbox; we never ask for your Gmail password",
  "Eligibility checked by clear rules, with the reason for every result",
  "You review everything AI extracts before relying on it",
];

export function AuthLayout({ title, subtitle, children }: { title: string; subtitle: ReactNode; children: ReactNode }) {
  return (
    <div className="grid min-h-dvh lg:grid-cols-2">
      <aside className="relative hidden overflow-hidden bg-brand-950 p-12 text-white lg:flex lg:flex-col">
        <div
          aria-hidden="true"
          className="absolute -right-24 -top-24 size-96 rounded-full bg-brand-600/40 blur-3xl"
        />
        <div aria-hidden="true" className="absolute -bottom-32 -left-16 size-96 rounded-full bg-cyan-500/20 blur-3xl" />
        <Link to="/" className="relative inline-flex w-fit items-center gap-2.5 text-lg font-semibold">
          <Logo className="[&_span]:text-white" />
        </Link>
        <div className="relative mt-auto max-w-md">
          <h2 className="text-3xl font-semibold leading-tight tracking-tight">
            Every placement email, turned into a clear decision.
          </h2>
          <ul className="mt-8 space-y-4">
            {points.map((point) => (
              <li key={point} className="flex gap-3 text-brand-100">
                <CheckCircle2 className="mt-0.5 size-5 shrink-0 text-cyan-300" aria-hidden="true" />
                <span>{point}</span>
              </li>
            ))}
          </ul>
        </div>
      </aside>

      <div className="flex flex-col px-4 py-6 sm:px-8">
        <div className="flex items-center justify-between">
          <Link to="/" className="lg:invisible" aria-label="PlacementHub home">
            <Logo />
          </Link>
          <ThemeToggle />
        </div>
        <main className="mx-auto flex w-full max-w-sm flex-1 flex-col justify-center py-10">
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900 dark:text-white">{title}</h1>
          <p className="mt-2 text-sm text-slate-500 dark:text-slate-400">{subtitle}</p>
          <div className="mt-8">{children}</div>
        </main>
      </div>
    </div>
  );
}
