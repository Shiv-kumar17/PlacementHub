import { CheckCircle2, Circle, GraduationCap, Inbox, Mail, type LucideIcon } from "lucide-react";
import { Link } from "react-router";
import { useCurrentUser, usePreferences, useProfile, useStudentSkills } from "../api/queries";
import { PageHeader } from "../components/layout/PageHeader";
import { Badge } from "../components/ui/Badge";
import { buttonClasses } from "../components/ui/buttonClasses";
import { Card, CardBody, CardHeader } from "../components/ui/Card";
import { EmptyState } from "../components/ui/EmptyState";
import { Skeleton } from "../components/ui/Skeleton";
import { formatLpa } from "../lib/format";

/**
 * Dashboard for Phase 1. It shows only real data (the student's own profile) and honest
 * empty states for features that don't exist yet; no placeholder numbers.
 */
export function DashboardPage() {
  const { data: user } = useCurrentUser();
  const profile = useProfile();
  const skills = useStudentSkills();
  const preferences = usePreferences();

  const hasSkills = (skills.data?.length ?? 0) > 0;
  const hasPreferences = (preferences.data?.version ?? null) !== null;
  const firstName = user?.fullName.split(" ")[0] ?? "";

  return (
    <>
      <PageHeader title={`Hi${firstName ? `, ${firstName}` : ""}`} description="Here's where your placement journey stands." />

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <Card className="lg:col-span-2">
          <CardHeader
            title="Opportunities"
            description="Drives detected from your placement emails will appear here."
          />
          <EmptyState
            icon={<Inbox className="size-6" aria-hidden="true" />}
            title="No opportunities yet"
            description="Email sync and AI extraction are the next milestone (Phase 2). Once you connect your college inbox, new drives and your eligibility will show up here automatically."
          />
        </Card>

        <Card>
          <CardHeader title="Your academics" action={<Link to="/app/profile" className={buttonClasses("ghost", "sm")}>Edit</Link>} />
          <CardBody>
            {profile.isPending ? (
              <div className="space-y-3">
                <Skeleton className="h-5 w-3/4" />
                <Skeleton className="h-16 w-full" />
              </div>
            ) : profile.data ? (
              <div className="space-y-4">
                <div className="flex items-start gap-3">
                  <GraduationCap className="mt-0.5 size-5 shrink-0 text-brand-600 dark:text-brand-400" aria-hidden="true" />
                  <div className="min-w-0">
                    <p className="truncate text-sm font-medium text-slate-900 dark:text-white">{profile.data.branchName}</p>
                    <p className="truncate text-sm text-slate-500 dark:text-slate-400">
                      {profile.data.collegeName} · Class of {profile.data.graduationYear}
                    </p>
                  </div>
                </div>
                <dl className="grid grid-cols-3 gap-3 text-center">
                  <Stat label="CGPA" value={profile.data.cgpa.toFixed(2)} />
                  <Stat label="Class 10" value={`${profile.data.class10Percentage}%`} />
                  <Stat
                    label={profile.data.class12Percentage !== null ? "Class 12" : "Diploma"}
                    value={`${profile.data.class12Percentage ?? profile.data.diplomaPercentage ?? "—"}%`}
                  />
                </dl>
                <div className="flex flex-wrap gap-2">
                  <Badge tone={profile.data.activeBacklogs === 0 ? "success" : "warning"}>
                    {profile.data.activeBacklogs} active backlog{profile.data.activeBacklogs === 1 ? "" : "s"}
                  </Badge>
                  {preferences.data?.expectedCtc && (
                    <Badge tone="brand">Target {formatLpa(preferences.data.expectedCtc.amountPaise)}</Badge>
                  )}
                </div>
              </div>
            ) : null}
          </CardBody>
        </Card>

        <Card className="lg:col-span-3">
          <CardHeader title="Getting started" description="Complete these to get the most out of PlacementHub." />
          <CardBody>
            <ul className="divide-y divide-slate-200 dark:divide-slate-800">
              <ChecklistItem done={Boolean(profile.data)} title="Add your academic details" to="/app/profile" />
              <ChecklistItem
                done={hasSkills}
                title="Add your skills"
                detail={hasSkills ? `${skills.data?.length} skills added` : "Used to match you with job requirements"}
                to="/app/profile?tab=skills"
              />
              <ChecklistItem
                done={hasPreferences}
                title="Set your job preferences"
                detail="Roles, locations and expected CTC"
                to="/app/profile?tab=preferences"
              />
              <ChecklistItem
                done={false}
                title="Connect your college Gmail"
                detail="Read-only. Arrives with email sync in Phase 2."
                icon={Mail}
              />
            </ul>
          </CardBody>
        </Card>
      </div>
    </>
  );
}

function Stat({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-lg bg-slate-50 px-2 py-3 dark:bg-slate-800/60">
      <dt className="text-xs text-slate-500 dark:text-slate-400">{label}</dt>
      <dd className="mt-1 text-lg font-semibold tabular-nums text-slate-900 dark:text-white">{value}</dd>
    </div>
  );
}

function ChecklistItem({
  done,
  title,
  detail,
  to,
  icon: Icon,
}: {
  done: boolean;
  title: string;
  detail?: string;
  to?: string;
  icon?: LucideIcon;
}) {
  const StatusIcon = done ? CheckCircle2 : (Icon ?? Circle);
  return (
    <li className="flex items-center gap-3 py-3">
      <StatusIcon
        className={done ? "size-5 shrink-0 text-emerald-600" : "size-5 shrink-0 text-slate-300 dark:text-slate-600"}
        aria-label={done ? "Done" : "Not done"}
      />
      <div className="min-w-0 flex-1">
        <p className={done ? "text-sm text-slate-500 line-through dark:text-slate-400" : "text-sm font-medium text-slate-900 dark:text-white"}>
          {title}
        </p>
        {detail && <p className="text-xs text-slate-500 dark:text-slate-400">{detail}</p>}
      </div>
      {!done &&
        (to ? (
          <Link to={to} className={buttonClasses("secondary", "sm")}>
            Start
          </Link>
        ) : (
          <Badge>Soon</Badge>
        ))}
    </li>
  );
}
