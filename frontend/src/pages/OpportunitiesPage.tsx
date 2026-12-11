import { CalendarClock, Inbox, Plus } from "lucide-react";
import { useState } from "react";
import { Link } from "react-router";
import { useOpportunities, useVerdicts } from "../api/queries";
import type { OpportunitySummary, Verdict } from "../api/types";
import { PageHeader } from "../components/layout/PageHeader";
import { Alert } from "../components/ui/Alert";
import { Badge } from "../components/ui/Badge";
import { buttonClasses } from "../components/ui/buttonClasses";
import { Card } from "../components/ui/Card";
import { EmptyState } from "../components/ui/EmptyState";
import { Skeleton } from "../components/ui/Skeleton";
import { EMPLOYMENT_LABELS } from "../features/opportunities/labels";
import { VerdictBadge } from "../features/opportunities/VerdictBadge";
import { cn } from "../lib/cn";
import { daysUntil, formatDeadline, formatLpa, formatRupees } from "../lib/format";

type Filter = "ALL" | Verdict;
const FILTERS: { id: Filter; label: string }[] = [
  { id: "ALL", label: "All" },
  { id: "ELIGIBLE", label: "Eligible" },
  { id: "UNCERTAIN", label: "Check details" },
  { id: "NOT_ELIGIBLE", label: "Not eligible" },
];

export function OpportunitiesPage() {
  const opportunities = useOpportunities();
  const verdicts = useVerdicts();
  const [filter, setFilter] = useState<Filter>("ALL");
  const verdictOf = new Map((verdicts.data ?? []).map((v) => [v.opportunityId, v.verdict]));
  const all = opportunities.data ?? [];
  const shown = filter === "ALL" ? all : all.filter((o) => verdictOf.get(o.id) === filter);

  return (
    <>
      <PageHeader
        title="Opportunities"
        description="Drives from the placement emails you've added, soonest deadline first."
        action={
          <Link to="/app/opportunities/new" className={buttonClasses("primary")}>
            <Plus className="size-4" aria-hidden="true" />
            Add placement email
          </Link>
        }
      />

      {opportunities.isError && <Alert tone="error">{opportunities.error.message}</Alert>}

      {opportunities.isPending ? (
        <div className="space-y-3">
          {[0, 1, 2].map((i) => (
            <Skeleton key={i} className="h-20 w-full" />
          ))}
        </div>
      ) : all.length === 0 ? (
        <Card>
          <EmptyState
            icon={<Inbox className="size-6" aria-hidden="true" />}
            title="No opportunities yet"
            description="Paste a placement email (or try the sample) and the drive will appear here with your eligibility."
            action={
              <Link to="/app/opportunities/new" className={buttonClasses("primary")}>
                Add placement email
              </Link>
            }
          />
        </Card>
      ) : (
        <>
          <div role="group" aria-label="Filter by eligibility" className="mb-4 flex flex-wrap gap-2">
            {FILTERS.map((f) => {
              const count = f.id === "ALL" ? all.length : all.filter((o) => verdictOf.get(o.id) === f.id).length;
              return (
                <button
                  key={f.id}
                  type="button"
                  aria-pressed={filter === f.id}
                  onClick={() => setFilter(f.id)}
                  className={cn(
                    "rounded-full border px-3 py-1 text-sm transition-colors",
                    filter === f.id
                      ? "border-brand-500 bg-brand-600 text-white dark:bg-brand-500"
                      : "border-slate-300 text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800",
                  )}
                >
                  {f.label} <span className="tabular-nums opacity-75">{count}</span>
                </button>
              );
            })}
          </div>
          {shown.length === 0 ? (
            <p className="py-10 text-center text-sm text-slate-500">Nothing in this filter.</p>
          ) : (
            <ul className="space-y-3">
              {shown.map((o) => (
                <li key={o.id}>
                  <OpportunityRow opportunity={o} verdict={verdictOf.get(o.id)} />
                </li>
              ))}
            </ul>
          )}
        </>
      )}
    </>
  );
}

function OpportunityRow({ opportunity: o, verdict }: { opportunity: OpportunitySummary; verdict: Verdict | undefined }) {
  const pay = o.ctc ? formatLpa(o.ctc.amountPaise) : o.stipendMonthly ? `${formatRupees(o.stipendMonthly.amountPaise)}/month` : null;
  const days = o.registrationDeadline ? daysUntil(o.registrationDeadline) : null;
  return (
    <Link
      to={`/app/opportunities/${o.id}`}
      className="block rounded-xl border border-slate-200 bg-white p-4 shadow-xs transition-colors hover:border-brand-300 dark:border-slate-800 dark:bg-slate-900 dark:hover:border-brand-700"
    >
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="flex flex-wrap items-center gap-2">
            <span className="truncate font-semibold text-slate-900 dark:text-white">{o.company.name}</span>
            {o.demo && <Badge>Demo</Badge>}
            {o.status !== "OPEN" && <Badge tone="neutral">{o.status.toLowerCase()}</Badge>}
          </p>
          <p className="mt-0.5 truncate text-sm text-slate-600 dark:text-slate-400">
            {o.title ?? "Role not stated"}
            {o.employmentType && ` · ${EMPLOYMENT_LABELS[o.employmentType]}`}
            {pay && ` · ${pay}`}
          </p>
        </div>
        <VerdictBadge verdict={verdict} />
      </div>
      <p className="mt-3 flex items-center gap-1.5 text-xs text-slate-500 dark:text-slate-400">
        <CalendarClock className="size-3.5" aria-hidden="true" />
        {o.registrationDeadline ? (
          <>
            Register by {formatDeadline(o.registrationDeadline, o.deadlineTimeStated)}
            {days !== null && (
              <span className={cn("font-medium", days < 0 ? "text-slate-400" : days <= 2 ? "text-rose-600" : "")}>
                {days < 0 ? " · closed" : days === 0 ? " · today" : ` · ${days} day${days === 1 ? "" : "s"} left`}
              </span>
            )}
          </>
        ) : (
          "Deadline not mentioned"
        )}
      </p>
    </Link>
  );
}
