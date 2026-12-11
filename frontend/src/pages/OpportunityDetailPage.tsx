import {
  ArrowLeft,
  Ban,
  CalendarClock,
  CheckCircle2,
  CircleHelp,
  Megaphone,
  MinusCircle,
  Quote,
  XCircle,
  type LucideIcon,
} from "lucide-react";
import { useState } from "react";
import { Link, useParams } from "react-router";
import { useOpportunity, useOpportunityEligibility } from "../api/queries";
import type { HistoryItem, HistoryType, OpportunityDetail, RuleOutcome } from "../api/types";
import { Alert } from "../components/ui/Alert";
import { Badge } from "../components/ui/Badge";
import { Card, CardBody, CardHeader } from "../components/ui/Card";
import { FormSkeleton, Skeleton } from "../components/ui/Skeleton";
import { EditOpportunityForm } from "../features/opportunities/EditOpportunityForm";
import { ExternalLinkConfirm } from "../features/opportunities/ExternalLinkConfirm";
import { Button } from "../components/ui/Button";
import { EMPLOYMENT_LABELS, OUTCOME_LABELS, RULE_LABELS, VERDICT_META, fieldLabel } from "../features/opportunities/labels";
import { VerdictBadge } from "../features/opportunities/VerdictBadge";
import { cn } from "../lib/cn";
import { formatDeadline, formatLpa, formatRupees } from "../lib/format";

const OUTCOME_ICON: Record<RuleOutcome, { icon: LucideIcon; className: string }> = {
  PASS: { icon: CheckCircle2, className: "text-emerald-600" },
  FAIL: { icon: XCircle, className: "text-rose-600" },
  UNKNOWN: { icon: CircleHelp, className: "text-amber-600" },
  NOT_STATED: { icon: MinusCircle, className: "text-slate-400" },
};

export function OpportunityDetailPage() {
  const { id = "" } = useParams();
  const opportunity = useOpportunity(id);
  const [editing, setEditing] = useState(false);

  if (opportunity.isPending) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-8 w-64" />
        <FormSkeleton rows={4} />
      </div>
    );
  }
  if (opportunity.isError) {
    return (
      <Alert tone="error" title={opportunity.error.message}>
        <Link to="/app/opportunities" className="underline">
          Back to opportunities
        </Link>
      </Alert>
    );
  }
  const o = opportunity.data;
  return (
    <>
      <Link
        to="/app/opportunities"
        className="mb-4 inline-flex items-center gap-1 text-sm font-medium text-slate-500 hover:text-slate-800 dark:hover:text-slate-200"
      >
        <ArrowLeft className="size-4" aria-hidden="true" /> Opportunities
      </Link>
      <div className="mb-6 flex flex-wrap items-start justify-between gap-4">
       <div>
        <div className="flex flex-wrap items-center gap-2">
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900 dark:text-white">{o.company.name}</h1>
          {o.demo && <Badge>Demo data</Badge>}
          {o.employmentType && <Badge tone="brand">{EMPLOYMENT_LABELS[o.employmentType]}</Badge>}
        </div>
        <p className="mt-1 text-slate-600 dark:text-slate-400">
          {o.title ?? "Role not stated in the email"}
          {o.overriddenFields.includes("title") && <EditedMark />}
        </p>
       </div>
        {!editing && (
          <Button variant="secondary" onClick={() => setEditing(true)}>
            Edit details
          </Button>
        )}
      </div>

      {o.status === "CANCELLED" && (
        <Alert tone="error" title="This drive was cancelled" className="mb-6">
          {cancellationSource(o.history) ?? "A follow-up email from the placement cell cancelled it."}
        </Alert>
      )}

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-6 lg:col-span-2">
          <EligibilityCard id={o.id} />
          {editing ? (
            <Card>
              <CardHeader
                title="Correct the details"
                description="Fix anything the reader got wrong. Your corrections are kept even if a later email says otherwise."
              />
              <CardBody className="py-6">
                <EditOpportunityForm opportunity={o} onDone={() => setEditing(false)} />
              </CardBody>
            </Card>
          ) : (
            <RequirementsCard o={o} />
          )}
        </div>
        <div className="space-y-6">
          <KeyFactsCard o={o} />
          {o.history.length > 0 && <UpdatesCard history={o.history} />}
          <SourcesCard o={o} />
        </div>
      </div>
    </>
  );
}

function EligibilityCard({ id }: { id: string }) {
  const eligibility = useOpportunityEligibility(id);
  return (
    <Card>
      <CardHeader
        title="Your eligibility"
        description="Checked by fixed rules against your profile. No AI is involved in this decision."
        action={eligibility.data && <VerdictBadge verdict={eligibility.data.verdict} />}
      />
      <CardBody>
        {eligibility.isPending ? (
          <FormSkeleton rows={3} />
        ) : eligibility.isError ? (
          <Alert tone="error">{eligibility.error.message}</Alert>
        ) : !eligibility.data ? (
          <Alert tone="info">Add your academic profile to see whether you're eligible.</Alert>
        ) : (
          <>
            <p className="mb-4 text-sm text-slate-600 dark:text-slate-400">{VERDICT_META[eligibility.data.verdict].summary}</p>
            <ul className="divide-y divide-slate-200 dark:divide-slate-800">
              {eligibility.data.rules.map((rule) => {
                const { icon: Icon, className } = OUTCOME_ICON[rule.outcome];
                return (
                  <li key={rule.rule} className="flex gap-3 py-2.5">
                    <Icon className={cn("mt-0.5 size-5 shrink-0", className)} aria-hidden="true" />
                    <div className="min-w-0 text-sm">
                      <p className="font-medium text-slate-900 dark:text-white">
                        {RULE_LABELS[rule.rule] ?? rule.rule}
                        <span className="sr-only">: {OUTCOME_LABELS[rule.outcome]}</span>
                      </p>
                      <p className="text-slate-600 dark:text-slate-400">{rule.reason}</p>
                    </div>
                  </li>
                );
              })}
            </ul>
            <p className="mt-3 text-xs text-slate-500">
              Out of date? Update your <Link to="/app/profile" className="underline">profile</Link> or skills; verdicts recalculate
              automatically.
            </p>
          </>
        )}
      </CardBody>
    </Card>
  );
}

function Evidence({ quote, edited = false }: { quote: string | undefined; edited?: boolean }) {
  if (!quote) return null;
  return (
    <details className="group mt-1">
      <summary className="inline-flex cursor-pointer items-center gap-1 text-xs text-brand-700 hover:underline dark:text-brand-300">
        <Quote className="size-3" aria-hidden="true" /> {edited ? "What the email said" : "From the email"}
      </summary>
      <blockquote className="mt-1 border-l-2 border-brand-200 pl-2 text-xs italic text-slate-600 dark:border-brand-800 dark:text-slate-400">
        {quote}
      </blockquote>
    </details>
  );
}

function EditedMark() {
  return (
    <Badge tone="brand" className="ml-2 align-middle">
      Edited by you
    </Badge>
  );
}

function Row({ label, value, quote, edited = false }: { label: string; value: string | null; quote?: string; edited?: boolean }) {
  return (
    <div className="grid grid-cols-3 gap-3 py-2.5 text-sm">
      <dt className="text-slate-500 dark:text-slate-400">{label}</dt>
      <dd className="col-span-2 text-slate-900 dark:text-slate-100">
        {value ?? <span className="text-slate-400">Not mentioned</span>}
        {edited && <EditedMark />}
        {value && <Evidence quote={quote} edited={edited} />}
      </dd>
    </div>
  );
}

function RequirementsCard({ o }: { o: OpportunityDetail }) {
  const r = o.requirements;
  const branches = r.allBranches
    ? "All branches"
    : [...r.eligibleBranches.map((b) => b.code), ...r.unmatchedBranches.map((u) => `"${u}" (not recognised)`)].join(", ") || null;
  const backlogs = (n: number | null) => (n === null ? null : n === 0 ? "None allowed" : `Up to ${n}`);
  return (
    <Card>
      <CardHeader title="What the email asks for" description="Each value links to the line it was read from." />
      <CardBody>
        <dl className="divide-y divide-slate-200 dark:divide-slate-800">
          <Row edited={o.overriddenFields.includes("minCgpa")} label="CGPA" value={r.minCgpa === null ? null : `${r.minCgpa.toFixed(2)} or above`} quote={o.evidence.minCgpa} />
          <Row edited={o.overriddenFields.includes("minClass10Pct")} label="Class 10" value={r.minClass10Pct === null ? null : `${r.minClass10Pct}% or above`} quote={o.evidence.minClass10Pct} />
          <Row edited={o.overriddenFields.includes("minClass12Pct")} label="Class 12" value={r.minClass12Pct === null ? null : `${r.minClass12Pct}% or above`} quote={o.evidence.minClass12Pct} />
          <Row edited={o.overriddenFields.includes("eligibleBranches") || o.overriddenFields.includes("allBranches")} label="Branches" value={branches} quote={o.evidence.eligibleBranchesRaw} />
          <Row edited={o.overriddenFields.includes("gradYears")} label="Batch" value={r.gradYears.length ? r.gradYears.join(", ") : null} quote={o.evidence.gradYears} />
          <Row edited={o.overriddenFields.includes("maxActiveBacklogs")} label="Active backlogs" value={backlogs(r.maxActiveBacklogs)} quote={o.evidence.maxActiveBacklogs} />
          <Row edited={o.overriddenFields.includes("maxHistoricalBacklogs")} label="Backlog history" value={backlogs(r.maxHistoricalBacklogs)} quote={o.evidence.maxHistoricalBacklogs} />
          <Row edited={o.overriddenFields.includes("mandatorySkills")} label="Required skills" value={r.mandatorySkills.join(", ") || null} quote={o.evidence.mandatorySkills} />
          <Row edited={o.overriddenFields.includes("preferredSkills")} label="Good to have" value={r.preferredSkills.join(", ") || null} quote={o.evidence.preferredSkills} />
          {r.extraConditions && <Row edited={o.overriddenFields.includes("extraConditions")} label="Other conditions" value={r.extraConditions} quote={o.evidence.extraConditionsRaw} />}
        </dl>
      </CardBody>
    </Card>
  );
}

function KeyFactsCard({ o }: { o: OpportunityDetail }) {
  const pay = [o.ctc && `${formatLpa(o.ctc.amountPaise)} CTC`, o.stipendMonthly && `${formatRupees(o.stipendMonthly.amountPaise)}/month stipend`]
    .filter(Boolean)
    .join(" · ");
  const missing = o.unknownFields.filter((f) => ["compensation", "registrationDeadline", "registrationUrl", "title", "employmentType"].includes(f));
  return (
    <Card>
      <CardHeader title="Key facts" />
      <CardBody>
        <dl className="divide-y divide-slate-200 dark:divide-slate-800">
          <Row edited={o.overriddenFields.includes("ctc") || o.overriddenFields.includes("stipendMonthly")} label="Pay" value={pay || null} quote={o.evidence.ctc ?? o.evidence.stipend} />
          <Row
            edited={o.overriddenFields.includes("registrationDeadline")}
            label="Deadline"
            value={o.registrationDeadline ? formatDeadline(o.registrationDeadline, o.deadlineTimeStated) : null}
            quote={o.evidence.registrationDeadline}
          />
          {lastDeadlineChange(o.history)?.oldValue && (
            <p className="py-2 text-xs text-brand-700 dark:text-brand-300">
              Changed from {formatDeadline(lastDeadlineChange(o.history)?.oldValue ?? "", true)} by a follow-up email.
            </p>
          )}
          {o.registrationDeadline && (!o.deadlineTimeStated || !o.deadlineTimezoneStated) && (
            <p className="py-2 text-xs text-amber-700 dark:text-amber-400">
              {!o.deadlineTimeStated
                ? "No time was stated; treat the end of that day as the latest."
                : "No time zone was stated; India Standard Time was assumed."}
            </p>
          )}
          <Row edited={o.overriddenFields.includes("bondDetails")} label="Bond" value={o.bondDetails} />
        </dl>
        {o.registrationUrl && (
          <div className="mt-4">
            <ExternalLinkConfirm url={o.registrationUrl} />
          </div>
        )}
        {missing.length > 0 && (
          <p className="mt-4 text-xs text-slate-500">Not in the email: {missing.map(fieldLabel).join(", ")}.</p>
        )}
      </CardBody>
    </Card>
  );
}

const HISTORY_META: Record<HistoryType, { icon: LucideIcon; label: string }> = {
  DEADLINE_CHANGED: { icon: CalendarClock, label: "Deadline changed" },
  CANCELLED: { icon: Ban, label: "Drive cancelled" },
  SHORTLIST_NOTICE: { icon: Megaphone, label: "Shortlist announced" },
  ASSESSMENT_NOTICE: { icon: Megaphone, label: "Online assessment notice" },
  INTERVIEW_NOTICE: { icon: Megaphone, label: "Interview schedule" },
  RESULT_NOTICE: { icon: Megaphone, label: "Result announced" },
};

function lastDeadlineChange(history: HistoryItem[]): HistoryItem | undefined {
  return [...history].reverse().find((h) => h.type === "DEADLINE_CHANGED");
}

function cancellationSource(history: HistoryItem[]): string | null {
  const event = [...history].reverse().find((h) => h.type === "CANCELLED");
  return event?.emailSubject ? `From the email "${event.emailSubject}".` : null;
}

/** Changes made by follow-up emails, newest first. */
function UpdatesCard({ history }: { history: HistoryItem[] }) {
  return (
    <Card>
      <CardHeader title="Updates" description="Changes from follow-up emails." />
      <CardBody>
        <ol className="space-y-3">
          {[...history].reverse().map((h, i) => {
            const { icon: Icon, label } = HISTORY_META[h.type];
            return (
              <li key={i} className="flex gap-3 text-sm">
                <Icon className="mt-0.5 size-4 shrink-0 text-slate-400" aria-hidden="true" />
                <div className="min-w-0">
                  <p className="font-medium text-slate-900 dark:text-white">{label}</p>
                  {h.type === "DEADLINE_CHANGED" && h.newValue && (
                    <p className="text-slate-600 dark:text-slate-400">
                      {h.oldValue ? `${formatDeadline(h.oldValue, true)} → ` : "Now "}
                      {formatDeadline(h.newValue, true)}
                    </p>
                  )}
                  <p className="truncate text-xs text-slate-500">
                    {new Date(h.at).toLocaleDateString("en-IN", { day: "numeric", month: "short" })}
                    {h.emailSubject && ` · ${h.emailSubject}`}
                  </p>
                </div>
              </li>
            );
          })}
        </ol>
      </CardBody>
    </Card>
  );
}

function SourcesCard({ o }: { o: OpportunityDetail }) {
  return (
    <Card>
      <CardHeader title="From your emails" />
      <CardBody>
        <ul className="space-y-2 text-sm">
          {o.sources.map((s) => (
            <li key={s.emailId}>
              <p className="truncate text-slate-900 dark:text-slate-100">{s.subject ?? "(no subject)"}</p>
              <p className="text-xs text-slate-500">
                {new Date(s.receivedAt).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" })}
                {s.relation === "DUPLICATE" && " · same drive, linked"}
                {s.relation === "UPDATED_DEADLINE" && " · changed the deadline"}
                {s.relation === "CANCELLED" && " · cancelled the drive"}
              </p>
            </li>
          ))}
        </ul>
      </CardBody>
    </Card>
  );
}
