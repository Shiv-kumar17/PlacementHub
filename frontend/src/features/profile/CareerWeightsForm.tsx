import { useQueryClient } from "@tanstack/react-query";
import { useId, useState, type FormEvent } from "react";
import { queryKeys, useSaveCareerWeights } from "../../api/queries";
import {
  CAREER_FACTORS,
  COMPANY_CATEGORIES,
  type CareerWeights,
  type CareerWeightValues,
  type CompanyCategory,
} from "../../api/types";
import { Alert } from "../../components/ui/Alert";
import { Button } from "../../components/ui/Button";
import { useToast } from "../../components/ui/Toast";
import { cn } from "../../lib/cn";
import { FormError } from "./FormError";

const IMPORTANCE = ["Ignore", "", "Low", "", "", "Medium", "", "", "High", "", "Critical"];

function toValues(weights: CareerWeights): CareerWeightValues {
  return Object.fromEntries(CAREER_FACTORS.map((f) => [f.key, weights[f.key]])) as CareerWeightValues;
}

/**
 * How much each factor matters (0–10). These feed the Career Fit Score:
 * score = Σ(factor score × weight) / Σ(weight). It ranks options, it is not a chance of selection.
 */
export function CareerWeightsForm({ initial }: { initial: CareerWeights }) {
  const [values, setValues] = useState<CareerWeightValues>(() => toValues(initial));
  const [companyTypes, setCompanyTypes] = useState<CompanyCategory[]>(initial.preferredCompanyTypes);
  const save = useSaveCareerWeights();
  const toast = useToast();
  const queryClient = useQueryClient();
  const baseId = useId();

  const total = Object.values(values).reduce((sum, v) => sum + v, 0);

  const toggleType = (type: CompanyCategory) =>
    setCompanyTypes((current) => (current.includes(type) ? current.filter((t) => t !== type) : [...current, type]));

  const submit = (event: FormEvent) => {
    event.preventDefault();
    save.mutate(
      { ...values, preferredCompanyTypes: companyTypes, version: initial.version },
      { onSuccess: () => toast.success("Career priorities saved.") },
    );
  };

  return (
    <form onSubmit={submit} className="space-y-6">
      <FormError error={save.error} onReload={() => queryClient.invalidateQueries({ queryKey: queryKeys.weights })} />
      {!initial.customized && (
        <Alert tone="info">You are using the default (every factor equally important). Adjust and save to personalise.</Alert>
      )}

      <div className="grid gap-x-8 gap-y-5 md:grid-cols-2">
        {CAREER_FACTORS.map((factor) => {
          const id = `${baseId}-${factor.key}`;
          const value = values[factor.key];
          return (
            <div key={factor.key}>
              <div className="flex items-baseline justify-between gap-2">
                <label htmlFor={id} className="text-sm font-medium text-slate-800 dark:text-slate-200">
                  {factor.label}
                </label>
                <span className="text-sm tabular-nums text-slate-500 dark:text-slate-400">
                  {value}
                  {IMPORTANCE[value] ? ` · ${IMPORTANCE[value]}` : ""}
                </span>
              </div>
              <input
                id={id}
                type="range"
                min={0}
                max={10}
                step={1}
                value={value}
                onChange={(e) => setValues((current) => ({ ...current, [factor.key]: Number(e.target.value) }))}
                className="mt-2 w-full accent-brand-600"
                aria-describedby={`${id}-hint`}
              />
              <p id={`${id}-hint`} className="text-xs text-slate-500 dark:text-slate-400">
                {factor.hint}
              </p>
            </div>
          );
        })}
      </div>

      <fieldset>
        <legend className="text-sm font-medium text-slate-800 dark:text-slate-200">Company types you prefer</legend>
        <div className="mt-2 flex flex-wrap gap-2">
          {COMPANY_CATEGORIES.map((type) => {
            const active = companyTypes.includes(type.value);
            return (
              <button
                key={type.value}
                type="button"
                aria-pressed={active}
                onClick={() => toggleType(type.value)}
                className={cn(
                  "rounded-full border px-3 py-1 text-sm transition-colors",
                  active
                    ? "border-brand-500 bg-brand-600 text-white dark:bg-brand-500"
                    : "border-slate-300 text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800",
                )}
              >
                {type.label}
              </button>
            );
          })}
        </div>
      </fieldset>

      {total === 0 && (
        <Alert tone="warning">At least one factor needs a weight above 0, otherwise there is nothing to rank by.</Alert>
      )}

      <div className="flex justify-end">
        <Button type="submit" loading={save.isPending} disabled={total === 0}>
          Save priorities
        </Button>
      </div>
    </form>
  );
}
