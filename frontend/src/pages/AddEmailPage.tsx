import { ArrowRight, FlaskConical, Info } from "lucide-react";
import { useState, type FormEvent } from "react";
import { Link } from "react-router";
import { toApiError } from "../api/errors";
import { usePasteEmail } from "../api/queries";
import type { IngestionResult } from "../api/types";
import { PageHeader } from "../components/layout/PageHeader";
import { Alert } from "../components/ui/Alert";
import { Badge } from "../components/ui/Badge";
import { Button } from "../components/ui/Button";
import { buttonClasses } from "../components/ui/buttonClasses";
import { Card, CardBody, CardHeader } from "../components/ui/Card";
import { TextAreaField, TextField } from "../components/ui/Field";
import { fieldLabel } from "../features/opportunities/labels";
import { SAMPLE_EMAIL } from "../features/opportunities/sampleEmail";

const BODY_MAX = 100_000;

/**
 * Paste one placement email; PlacementHub reads it and creates the opportunity with an
 * eligibility check. Gmail sync will feed the same pipeline later.
 */
export function AddEmailPage() {
  const [subject, setSubject] = useState("");
  const [body, setBody] = useState("");
  const [sample, setSample] = useState(false);
  const paste = usePasteEmail();
  const error = paste.error ? toApiError(paste.error) : null;

  const submit = (event: FormEvent) => {
    event.preventDefault();
    paste.mutate({ subject: subject.trim() || undefined, body, sample });
  };

  const useSample = () => {
    setSubject(SAMPLE_EMAIL.subject);
    setBody(SAMPLE_EMAIL.body);
    setSample(true);
    paste.reset();
  };

  return (
    <>
      <PageHeader
        title="Add a placement email"
        description="Paste the text of an email from your placement cell. We'll pull out the details and check your eligibility."
      />

      <div className="grid gap-6 lg:grid-cols-5">
        <Card className="lg:col-span-3">
          <CardBody className="py-6">
            <form onSubmit={submit} className="space-y-5">
              {error && !error.isValidation && (
                <Alert tone="error">
                  {error.status === 429 ? "You've added a lot of emails in the last hour. Please try again later." : error.message}
                </Alert>
              )}
              <TextField
                label="Subject"
                maxLength={500}
                value={subject}
                onChange={(e) => setSubject(e.target.value)}
                hint="Optional, but it often names the company and role."
                error={error?.fieldErrors.subject}
              />
              <TextAreaField
                label="Email text"
                required
                rows={14}
                maxLength={BODY_MAX}
                value={body}
                onChange={(e) => {
                  setBody(e.target.value);
                  setSample(false); // edited text is no longer the fictional sample
                }}
                placeholder="Paste the whole email here, including the eligibility criteria and the registration link."
                error={error?.fieldErrors.body}
                className="font-mono"
              />
              <div className="flex flex-wrap items-center justify-between gap-3">
                <Button variant="ghost" icon={<FlaskConical className="size-4" />} onClick={useSample}>
                  Try a sample email
                </Button>
                <Button type="submit" loading={paste.isPending} disabled={body.trim().length === 0}>
                  Read email
                </Button>
              </div>
              {sample && (
                <p className="text-xs text-slate-500 dark:text-slate-400">
                  This is a fictional sample. Anything created from it is labelled <Badge>Demo</Badge>.
                </p>
              )}
            </form>
          </CardBody>
        </Card>

        <div className="space-y-6 lg:col-span-2">
          {paste.data ? (
            <ResultCard result={paste.data} />
          ) : (
            <Card>
              <CardHeader title="How it works" />
              <CardBody className="space-y-3 text-sm text-slate-600 dark:text-slate-400">
                <p>
                  The built-in reader looks for the company, role, pay, deadline, link and eligibility criteria. Every value it
                  keeps is backed by a quote from the email, which you can see on the opportunity page.
                </p>
                <p>Anything the email doesn't say is shown as "not mentioned", never guessed.</p>
                <p className="flex gap-2 rounded-lg bg-slate-50 p-3 text-xs dark:bg-slate-800/60">
                  <Info className="size-4 shrink-0 text-brand-600" aria-hidden="true" />
                  The text is stored in your account only and read on PlacementHub's own server. It is not sent to any outside
                  AI service.
                </p>
              </CardBody>
            </Card>
          )}
        </div>
      </div>
    </>
  );
}

function ResultCard({ result }: { result: IngestionResult }) {
  const found = result.opportunities.length > 0;
  const tone = found ? "success" : result.status === "FAILED" ? "error" : "info";
  const assumptions = result.issues.filter((i) => i.code === "ASSUMED");
  const dropped = result.issues.filter((i) => i.code !== "ASSUMED" && i.code !== "MISSING_COMPANY");
  return (
    <Card>
      <CardHeader title="Result" />
      <CardBody className="space-y-4">
        <Alert tone={tone}>{result.message}</Alert>
        {found && (
          <ul className="space-y-2">
            {result.opportunities.map((o) => (
              <li key={o.id}>
                <Link
                  to={`/app/opportunities/${o.id}`}
                  className="flex items-center justify-between gap-3 rounded-lg border border-slate-200 px-3 py-2 text-sm hover:border-brand-400 hover:bg-brand-50 dark:border-slate-700 dark:hover:bg-brand-950"
                >
                  <span className="min-w-0">
                    <span className="block truncate font-medium text-slate-900 dark:text-white">{o.companyName}</span>
                    <span className="block truncate text-slate-500">{o.title ?? "Role not stated"}</span>
                  </span>
                  <span className="flex shrink-0 items-center gap-2">
                    {o.change ? <Badge tone="brand">{o.change}</Badge> : !o.created && <Badge>Already added</Badge>}
                    <ArrowRight className="size-4 text-slate-400" aria-hidden="true" />
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        )}
        {assumptions.length > 0 && (
          <div className="text-sm">
            <p className="font-medium text-slate-800 dark:text-slate-200">Assumptions</p>
            <ul className="mt-1 list-disc space-y-1 pl-5 text-slate-600 dark:text-slate-400">
              {assumptions.map((i, n) => (
                <li key={n}>
                  {fieldLabel(i.field)}: {i.message}
                </li>
              ))}
            </ul>
          </div>
        )}
        {dropped.length > 0 && (
          <div className="text-sm">
            <p className="font-medium text-slate-800 dark:text-slate-200">Values left out</p>
            <ul className="mt-1 list-disc space-y-1 pl-5 text-slate-600 dark:text-slate-400">
              {dropped.map((i, n) => (
                <li key={n}>
                  {fieldLabel(i.field)}: {i.message}
                </li>
              ))}
            </ul>
          </div>
        )}
        <Link to="/app/opportunities" className={buttonClasses("secondary", "sm")}>
          See all opportunities
        </Link>
      </CardBody>
    </Card>
  );
}
