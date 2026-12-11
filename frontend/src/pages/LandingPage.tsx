import {
  ArrowRight,
  BadgeCheck,
  Building2,
  Inbox,
  KanbanSquare,
  LockKeyhole,
  Scale,
  ShieldCheck,
  Sparkles,
  type LucideIcon,
} from "lucide-react";
import { Link } from "react-router";
import { useCurrentUser } from "../api/queries";
import { Logo } from "../components/Logo";
import { ThemeToggle } from "../components/layout/ThemeToggle";
import { Badge } from "../components/ui/Badge";
import { buttonClasses } from "../components/ui/buttonClasses";

interface Feature {
  icon: LucideIcon;
  title: string;
  body: string;
  status: "available" | "building";
}

// Honest status per feature: "available" only when it works end to end today.
const features: Feature[] = [
  {
    icon: BadgeCheck,
    title: "Your academic profile",
    body: "CGPA, percentages, backlogs, skills and preferences in one place: the facts every eligibility check needs.",
    status: "available",
  },
  {
    icon: Inbox,
    title: "Inbox to opportunities",
    body: "Paste a placement email and it becomes a structured opportunity, every value quoted from the email. Read-only Gmail sync is next.",
    status: "available",
  },
  {
    icon: Scale,
    title: "Explainable eligibility",
    body: "Clear rules, not guesses: eligible, not eligible or check details, with the exact reason for each requirement.",
    status: "available",
  },
  {
    icon: Building2,
    title: "Company intelligence",
    body: "Company type, overview and alumni experiences, with sources and dates, and no invented facts.",
    status: "building",
  },
  {
    icon: Sparkles,
    title: "Career fit, your way",
    body: "Weight salary, growth, learning, location and more. Rankings explain themselves and show missing data.",
    status: "building",
  },
  {
    icon: KanbanSquare,
    title: "Application tracker",
    body: "From discovered to offer on one board, with deadline and interview reminders drawn from your emails.",
    status: "building",
  },
];

const steps = [
  { title: "Build your profile", body: "Academics, skills and what matters to you in a job. About five minutes." },
  { title: "Connect your inbox", body: "Read-only Google sign-in. We only look at placement-related emails." },
  { title: "Decide with evidence", body: "See which drives you qualify for, compare offers and track every round." },
];

export function LandingPage() {
  const { data: user } = useCurrentUser();

  return (
    <div className="min-h-dvh bg-white dark:bg-slate-950">
      <header className="sticky top-0 z-20 border-b border-slate-200/70 bg-white/80 backdrop-blur dark:border-slate-800/70 dark:bg-slate-950/80">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-4 sm:px-6">
          <Logo />
          <nav className="flex items-center gap-2" aria-label="Account">
            <ThemeToggle />
            {user ? (
              <Link to="/app" className={buttonClasses("primary", "sm")}>
                Open dashboard
              </Link>
            ) : (
              <>
                <Link to="/login" className={buttonClasses("ghost", "sm")}>
                  Sign in
                </Link>
                <Link to="/register" className={buttonClasses("primary", "sm")}>
                  Get started
                </Link>
              </>
            )}
          </nav>
        </div>
      </header>

      <main>
        {/* Hero */}
        <section className="relative overflow-hidden">
          <div
            aria-hidden="true"
            className="absolute inset-x-0 -top-40 mx-auto h-[28rem] max-w-4xl rounded-full bg-gradient-to-tr from-brand-200 via-cyan-100 to-transparent opacity-60 blur-3xl dark:from-brand-900 dark:via-cyan-950 dark:opacity-50"
          />
          <div className="relative mx-auto max-w-6xl px-4 pb-20 pt-16 text-center sm:px-6 sm:pt-24">
            <Badge tone="brand" className="mx-auto">
              In active development · built as an open student project
            </Badge>
            <h1 className="mx-auto mt-6 max-w-3xl text-4xl font-semibold tracking-tight text-slate-900 sm:text-5xl lg:text-6xl dark:text-white">
              Campus placements, <span className="text-brand-600 dark:text-brand-400">without the inbox chaos</span>
            </h1>
            <p className="mx-auto mt-6 max-w-2xl text-lg text-slate-600 dark:text-slate-300">
              PlacementHub reads your placement emails, checks your eligibility with clear rules and helps you compare
              offers using evidence, not rumours.
            </p>
            <div className="mt-10 flex flex-wrap items-center justify-center gap-3">
              <Link to={user ? "/app" : "/register"} className={buttonClasses("primary", "lg")}>
                {user ? "Go to your dashboard" : "Create your profile"}
                <ArrowRight className="size-4" aria-hidden="true" />
              </Link>
              <a href="#how-it-works" className={buttonClasses("secondary", "lg")}>
                How it works
              </a>
            </div>
          </div>
        </section>

        {/* Features */}
        <section className="border-t border-slate-200 bg-slate-50 py-20 dark:border-slate-800 dark:bg-slate-900/40" aria-labelledby="features">
          <div className="mx-auto max-w-6xl px-4 sm:px-6">
            <h2 id="features" className="text-center text-3xl font-semibold tracking-tight text-slate-900 dark:text-white">
              One place for every placement decision
            </h2>
            <p className="mx-auto mt-3 max-w-2xl text-center text-slate-600 dark:text-slate-400">
              Built step by step. Each card says whether you can use it today.
            </p>
            <div className="mt-12 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
              {features.map(({ icon: Icon, title, body, status }) => (
                <article
                  key={title}
                  className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs dark:border-slate-800 dark:bg-slate-900"
                >
                  <div className="flex items-center justify-between">
                    <div className="grid size-10 place-items-center rounded-lg bg-brand-50 text-brand-600 dark:bg-brand-950 dark:text-brand-300">
                      <Icon className="size-5" aria-hidden="true" />
                    </div>
                    {status === "available" ? (
                      <Badge tone="success">Available</Badge>
                    ) : (
                      <Badge tone="neutral">In development</Badge>
                    )}
                  </div>
                  <h3 className="mt-4 font-semibold text-slate-900 dark:text-white">{title}</h3>
                  <p className="mt-2 text-sm leading-relaxed text-slate-600 dark:text-slate-400">{body}</p>
                </article>
              ))}
            </div>
          </div>
        </section>

        {/* How it works */}
        <section id="how-it-works" className="scroll-mt-20 py-20" aria-labelledby="how">
          <div className="mx-auto max-w-6xl px-4 sm:px-6">
            <h2 id="how" className="text-center text-3xl font-semibold tracking-tight text-slate-900 dark:text-white">
              How it works
            </h2>
            <ol className="mt-12 grid gap-8 md:grid-cols-3">
              {steps.map((step, index) => (
                <li key={step.title} className="relative">
                  <span className="grid size-10 place-items-center rounded-full bg-brand-600 text-sm font-semibold text-white">
                    {index + 1}
                  </span>
                  <h3 className="mt-4 font-semibold text-slate-900 dark:text-white">{step.title}</h3>
                  <p className="mt-2 text-sm text-slate-600 dark:text-slate-400">{step.body}</p>
                </li>
              ))}
            </ol>
          </div>
        </section>

        {/* Privacy */}
        <section className="border-t border-slate-200 py-20 dark:border-slate-800" aria-labelledby="privacy">
          <div className="mx-auto grid max-w-6xl items-center gap-10 px-4 sm:px-6 lg:grid-cols-2">
            <div>
              <h2 id="privacy" className="text-3xl font-semibold tracking-tight text-slate-900 dark:text-white">
                Your inbox stays yours
              </h2>
              <p className="mt-4 text-slate-600 dark:text-slate-400">
                Placement emails are personal. PlacementHub is designed around minimal, read-only access and strict
                separation between students.
              </p>
            </div>
            <ul className="space-y-4">
              {[
                { icon: LockKeyhole, text: "Read-only Gmail access through Google. We never see or store your password." },
                { icon: ShieldCheck, text: "Each student can only ever access their own data, and this is enforced on the server." },
                { icon: BadgeCheck, text: "Disconnect any time; you can export or delete everything." },
              ].map(({ icon: Icon, text }) => (
                <li key={text} className="flex gap-3 rounded-xl border border-slate-200 p-4 dark:border-slate-800">
                  <Icon className="mt-0.5 size-5 shrink-0 text-brand-600 dark:text-brand-400" aria-hidden="true" />
                  <span className="text-sm text-slate-700 dark:text-slate-300">{text}</span>
                </li>
              ))}
            </ul>
          </div>
        </section>
      </main>

      <footer className="border-t border-slate-200 py-8 dark:border-slate-800">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-4 px-4 text-sm text-slate-500 sm:px-6">
          <Logo compact />
          <p>PlacementHub · a student-built placement assistant. Not affiliated with any college or company.</p>
        </div>
      </footer>
    </div>
  );
}
