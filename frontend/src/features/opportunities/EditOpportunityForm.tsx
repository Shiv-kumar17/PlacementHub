import { useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
import { queryKeys, useBranches, useCorrectOpportunity } from "../../api/queries";
import type { EmploymentType, OpportunityDetail, OpportunityStatus } from "../../api/types";
import { Button } from "../../components/ui/Button";
import { SelectField, TextAreaField, TextField } from "../../components/ui/Field";
import { useToast } from "../../components/ui/Toast";
import { FormError } from "../profile/FormError";
import { fieldErrorsOf } from "../profile/fieldErrors";
import { TagInput } from "../profile/TagInput";
import { buildCorrection, toState, type FormState } from "./correction";
import { EMPLOYMENT_LABELS } from "./labels";

const STATUSES: { value: OpportunityStatus; label: string }[] = [
  { value: "OPEN", label: "Open" },
  { value: "CLOSED", label: "Closed" },
  { value: "CANCELLED", label: "Cancelled" },
  { value: "COMPLETED", label: "Completed" },
];

/**
 * Correct what the reader got wrong (FR-3.5). Saved values become "edited by you" and later
 * emails never overwrite them; eligibility is recalculated on save.
 */
export function EditOpportunityForm({ opportunity, onDone }: { opportunity: OpportunityDetail; onDone: () => void }) {
  const [initial] = useState(() => toState(opportunity));
  const [form, setForm] = useState<FormState>(initial);
  const branches = useBranches();
  const save = useCorrectOpportunity(opportunity.id);
  const toast = useToast();
  const client = useQueryClient();
  const errors = fieldErrorsOf(save.error);

  const set = <K extends keyof FormState>(key: K, value: FormState[K]) => setForm((f) => ({ ...f, [key]: value }));
  const text = (key: keyof FormState) => (e: { target: { value: string } }) => set(key, e.target.value as never);

  const submit = (event: FormEvent) => {
    event.preventDefault();
    const patch = buildCorrection(initial, form, opportunity.version);
    if (Object.keys(patch).length === 1) {
      onDone(); // nothing changed
      return;
    }
    save.mutate(patch, {
      onSuccess: () => {
        toast.success("Saved. Eligibility was recalculated.");
        onDone();
      },
    });
  };

  const toggleBranch = (code: string) =>
    set("branches", form.branches.includes(code) ? form.branches.filter((c) => c !== code) : [...form.branches, code]);

  return (
    <form onSubmit={submit} className="space-y-6" aria-label="Correct opportunity details">
      <FormError
        error={save.error}
        onReload={() => {
          void client.invalidateQueries({ queryKey: queryKeys.opportunity(opportunity.id) });
          onDone();
        }}
      />

      <fieldset className="grid gap-4 sm:grid-cols-2">
        <legend className="mb-2 text-sm font-semibold text-slate-900 dark:text-white">The drive</legend>
        <TextField label="Role" maxLength={200} value={form.title} onChange={text("title")} error={errors.title} className="sm:col-span-2" />
        <SelectField label="Type" value={form.employmentType} onChange={text("employmentType")} error={errors.employmentType}>
          <option value="">Not stated</option>
          {(Object.keys(EMPLOYMENT_LABELS) as EmploymentType[]).map((t) => (
            <option key={t} value={t}>
              {EMPLOYMENT_LABELS[t]}
            </option>
          ))}
        </SelectField>
        <SelectField label="Status" value={form.status} onChange={text("status")} error={errors.status}>
          {STATUSES.map((s) => (
            <option key={s.value} value={s.value}>
              {s.label}
            </option>
          ))}
        </SelectField>
        <TextField label="CTC (LPA)" type="number" inputMode="decimal" min={0} step="0.01" value={form.ctcLpa}
          onChange={text("ctcLpa")} error={errors.ctc} hint="Empty = not stated" />
        <TextField label="Stipend (₹ per month)" type="number" inputMode="numeric" min={0} step="1" value={form.stipendRupees}
          onChange={text("stipendRupees")} error={errors.stipendMonthly} />
        <TextField label="Deadline (IST)" type="datetime-local" value={form.deadline} onChange={text("deadline")}
          error={errors.registrationDeadline} />
        <TextField label="Registration link" type="url" maxLength={2000} value={form.registrationUrl}
          onChange={text("registrationUrl")} error={errors.registrationUrl} placeholder="https://" />
        <TextField label="Bond" maxLength={500} value={form.bondDetails} onChange={text("bondDetails")} error={errors.bondDetails}
          className="sm:col-span-2" />
      </fieldset>

      <fieldset className="grid gap-4 sm:grid-cols-3">
        <legend className="mb-2 text-sm font-semibold text-slate-900 dark:text-white">Eligibility criteria</legend>
        <TextField label="Minimum CGPA" type="number" inputMode="decimal" min={0} max={10} step="0.01" value={form.minCgpa}
          onChange={text("minCgpa")} error={errors.minCgpa} hint="Empty = not stated" />
        <TextField label="Class 10 %" type="number" inputMode="decimal" min={0} max={100} step="0.01" value={form.minClass10Pct}
          onChange={text("minClass10Pct")} error={errors.minClass10Pct} />
        <TextField label="Class 12 %" type="number" inputMode="decimal" min={0} max={100} step="0.01" value={form.minClass12Pct}
          onChange={text("minClass12Pct")} error={errors.minClass12Pct} />
        <TextField label="Active backlogs allowed" type="number" inputMode="numeric" min={0} max={20} value={form.maxActiveBacklogs}
          onChange={text("maxActiveBacklogs")} error={errors.maxActiveBacklogs} />
        <TextField label="Backlog history allowed" type="number" inputMode="numeric" min={0} max={20}
          value={form.maxHistoricalBacklogs} onChange={text("maxHistoricalBacklogs")} error={errors.maxHistoricalBacklogs} />
        <TextField label="Batch (years)" value={form.gradYears} onChange={text("gradYears")} error={errors.gradYears}
          hint="e.g. 2027, 2028" />
      </fieldset>

      <fieldset>
        <legend className="text-sm font-medium text-slate-700 dark:text-slate-300">Eligible branches</legend>
        <label className="mt-2 flex items-center gap-2 text-sm">
          <input type="checkbox" checked={form.allBranches} onChange={(e) => set("allBranches", e.target.checked)} />
          Open to all branches
        </label>
        {!form.allBranches && (
          <div className="mt-2 grid gap-1 sm:grid-cols-3">
            {branches.data?.map((b) => (
              <label key={b.code} className="flex items-center gap-2 text-sm text-slate-700 dark:text-slate-300">
                <input type="checkbox" checked={form.branches.includes(b.code)} onChange={() => toggleBranch(b.code)} />
                <span className="truncate" title={b.name}>
                  {b.code} · {b.name}
                </span>
              </label>
            ))}
          </div>
        )}
        {errors.eligibleBranches && <p className="mt-1 text-sm text-rose-600">{errors.eligibleBranches}</p>}
        {opportunity.requirements.unmatchedBranches.length > 0 && (
          <p className="mt-2 text-xs text-amber-700 dark:text-amber-400">
            Saving the branch list replaces the names we couldn't recognise (
            {opportunity.requirements.unmatchedBranches.join(", ")}).
          </p>
        )}
      </fieldset>

      <div className="grid gap-4 sm:grid-cols-2">
        <TagInput label="Required skills" values={form.mandatorySkills} onChange={(v) => set("mandatorySkills", v)} max={30}
          error={errors.mandatorySkills} />
        <TagInput label="Good-to-have skills" values={form.preferredSkills} onChange={(v) => set("preferredSkills", v)} max={30}
          error={errors.preferredSkills} />
      </div>
      <TextAreaField label="Other conditions" rows={2} maxLength={1000} value={form.extraConditions}
        onChange={text("extraConditions")} error={errors.extraConditions}
        hint="Anything that needs a manual check, e.g. an education-gap rule." />

      <div className="flex justify-end gap-3">
        <Button variant="ghost" onClick={onDone}>
          Cancel
        </Button>
        <Button type="submit" loading={save.isPending}>
          Save corrections
        </Button>
      </div>
    </form>
  );
}
