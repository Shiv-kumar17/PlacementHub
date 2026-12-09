import { useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent, type ReactNode } from "react";
import { queryKeys, useSavePreferences } from "../../api/queries";
import type { Preferences } from "../../api/types";
import { Button } from "../../components/ui/Button";
import { TextAreaField, TextField } from "../../components/ui/Field";
import { useToast } from "../../components/ui/Toast";
import { lpaToPaise, paiseToLpa, parseNumberInput } from "../../lib/format";
import { FormError } from "./FormError";
import { fieldErrorsOf } from "./fieldErrors";
import { TagInput } from "./TagInput";

const GOALS_MAX = 2000;

interface PreferencesFormProps {
  initial: Preferences;
  submitLabel: string;
  onSaved?: () => void;
  secondaryAction?: ReactNode;
}

export function PreferencesForm({ initial, submitLabel, onSaved, secondaryAction }: PreferencesFormProps) {
  const [roles, setRoles] = useState<string[]>(initial.preferredRoles);
  const [locations, setLocations] = useState<string[]>(initial.preferredLocations);
  const [ctcLpa, setCtcLpa] = useState(initial.expectedCtc ? String(paiseToLpa(initial.expectedCtc.amountPaise)) : "");
  const [goals, setGoals] = useState(initial.careerGoals ?? "");
  const save = useSavePreferences();
  const toast = useToast();
  const queryClient = useQueryClient();
  const errors = fieldErrorsOf(save.error);

  const submit = (event: FormEvent) => {
    event.preventDefault();
    const lpa = parseNumberInput(ctcLpa);
    save.mutate(
      {
        preferredRoles: roles,
        preferredLocations: locations,
        expectedCtc: lpa === null || Number.isNaN(lpa) ? null : { amountPaise: lpaToPaise(lpa), currency: "INR" },
        careerGoals: goals.trim() || null,
        version: initial.version,
      },
      {
        onSuccess: () => {
          toast.success("Preferences saved.");
          onSaved?.();
        },
      },
    );
  };

  return (
    <form onSubmit={submit} className="space-y-5">
      <FormError
        error={save.error}
        onReload={() => queryClient.invalidateQueries({ queryKey: queryKeys.preferences })}
      />
      <TagInput
        label="Preferred roles"
        values={roles}
        onChange={setRoles}
        placeholder="e.g. Backend Developer"
        error={errors.preferredRoles}
      />
      <TagInput
        label="Preferred locations"
        values={locations}
        onChange={setLocations}
        placeholder="e.g. Bengaluru"
        error={errors.preferredLocations}
      />
      <TextField
        label="Expected CTC (LPA)"
        type="number"
        inputMode="decimal"
        min={0}
        step="0.1"
        placeholder="e.g. 8"
        value={ctcLpa}
        onChange={(e) => setCtcLpa(e.target.value)}
        error={errors["expectedCtc.amountPaise"]}
        hint="Lakh per annum, the total CTC you hope for. Optional."
        className="max-w-xs"
      />
      <TextAreaField
        label="Career goals"
        rows={4}
        maxLength={GOALS_MAX}
        value={goals}
        onChange={(e) => setGoals(e.target.value)}
        error={errors.careerGoals}
        hint={`${goals.length}/${GOALS_MAX} · What kind of work do you want to be doing in 3–5 years?`}
      />
      <div className="flex flex-wrap items-center justify-end gap-3">
        {secondaryAction}
        <Button type="submit" loading={save.isPending}>
          {submitLabel}
        </Button>
      </div>
    </form>
  );
}
