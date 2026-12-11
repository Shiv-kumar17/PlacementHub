import { Inbox, Plus } from "lucide-react";
import { Link } from "react-router";
import { useOpportunities, useVerdicts } from "../../api/queries";
import type { Verdict } from "../../api/types";
import { buttonClasses } from "../../components/ui/buttonClasses";
import { Card, CardBody, CardHeader } from "../../components/ui/Card";
import { EmptyState } from "../../components/ui/EmptyState";
import { Skeleton } from "../../components/ui/Skeleton";
import { cn } from "../../lib/cn";
import { daysUntil, formatDeadline } from "../../lib/format";
import { VERDICT_META } from "./labels";
import { VerdictBadge } from "./VerdictBadge";

const COUNT_STYLES: Record<Verdict, string> = {
  ELIGIBLE: "text-emerald-700 dark:text-emerald-400",
  UNCERTAIN: "text-amber-700 dark:text-amber-400",
  NOT_ELIGIBLE: "text-rose-700 dark:text-rose-400",
};

/** Dashboard card: real counts and the next deadlines. Empty until the student adds an email. */
export function OpportunitiesOverview() {
  const opportunities = useOpportunities();
  const verdicts = useVerdicts();
  const verdictOf = new Map((verdicts.data ?? []).map((v) => [v.opportunityId, v.verdict]));
  const all = opportunities.data ?? [];
  const upcoming = all
    .filter((o) => o.status === "OPEN" && o.registrationDeadline && daysUntil(o.registrationDeadline) >= 0)
    .slice(0, 3);

  return (
    <Card className="lg:col-span-2">
      <CardHeader
        title="Opportunities"
        description="From the placement emails you've added."
        action={
          all.length > 0 && (
            <Link to="/app/opportunities/new" className={buttonClasses("secondary", "sm")}>
              <Plus className="size-4" aria-hidden="true" /> Add email
            </Link>
          )
        }
      />
      {opportunities.isPending ? (
        <CardBody>
          <Skeleton className="h-24 w-full" />
        </CardBody>
      ) : all.length === 0 ? (
        <EmptyState
          icon={<Inbox className="size-6" aria-hidden="true" />}
          title="No opportunities yet"
          description="Paste a placement email and PlacementHub pulls out the drive and checks your eligibility. Gmail sync comes later in Phase 2."
          action={
            <Link to="/app/opportunities/new" className={buttonClasses("primary")}>
              Add placement email
            </Link>
          }
        />
      ) : (
        <CardBody className="space-y-5">
          <dl className="grid grid-cols-3 gap-3 text-center">
            {(Object.keys(COUNT_STYLES) as Verdict[]).map((v) => (
              <Link
                key={v}
                to="/app/opportunities"
                className="rounded-lg bg-slate-50 px-2 py-3 hover:bg-slate-100 dark:bg-slate-800/60 dark:hover:bg-slate-800"
              >
                <dt className="text-xs text-slate-500 dark:text-slate-400">{VERDICT_META[v].label}</dt>
                <dd className={cn("mt-1 text-2xl font-semibold tabular-nums", COUNT_STYLES[v])}>
                  {all.filter((o) => verdictOf.get(o.id) === v).length}
                </dd>
              </Link>
            ))}
          </dl>
          <div>
            <h3 className="text-sm font-medium text-slate-900 dark:text-white">Upcoming deadlines</h3>
            {upcoming.length === 0 ? (
              <p className="mt-2 text-sm text-slate-500">No open deadlines ahead.</p>
            ) : (
              <ul className="mt-2 divide-y divide-slate-200 dark:divide-slate-800">
                {upcoming.map((o) => (
                  <li key={o.id}>
                    <Link to={`/app/opportunities/${o.id}`} className="flex items-center justify-between gap-3 py-2 hover:opacity-80">
                      <span className="min-w-0">
                        <span className="block truncate text-sm font-medium text-slate-900 dark:text-white">{o.company.name}</span>
                        <span className="block text-xs text-slate-500">
                          {o.registrationDeadline && formatDeadline(o.registrationDeadline, o.deadlineTimeStated)}
                        </span>
                      </span>
                      <VerdictBadge verdict={verdictOf.get(o.id)} />
                    </Link>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </CardBody>
      )}
    </Card>
  );
}
