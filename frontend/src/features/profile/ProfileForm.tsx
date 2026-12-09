import { useQueryClient } from "@tanstack/react-query";
import { useState, type FormEvent } from "react";
import { queryKeys, useBranches, useSaveProfile } from "../../api/queries";
import { DEGREE_TYPES, type DegreeType, type Profile, type ProfileRequest } from "../../api/types";
import { Button } from "../../components/ui/Button";
import { SelectField, TextField } from "../../components/ui/Field";
import { useToast } from "../../components/ui/Toast";
import { numberToInput, parseNumberInput } from "../../lib/format";
import { FormError } from "./FormError";
import { fieldErrorsOf } from "./fieldErrors";

interface ProfileFormProps {
  /** Existing profile to edit, or null when creating one during onboarding. */
  initial: Profile | null;
  submitLabel: string;
  onSaved?: (profile: Profile) => void;
}

type FormState = Record<
  | "collegeName"
  | "degree"
  | "branchCode"
  | "specialization"
  | "graduationYear"
  | "currentSemester"
  | "cgpa"
  | "class10Percentage"
  | "class12Percentage"
  | "diplomaPercentage"
  | "activeBacklogs"
  | "historicalBacklogs",
  string
>;

function toFormState(p: Profile | null): FormState {
  return {
    collegeName: p?.collegeName ?? "",
    degree: p?.degree ?? "",
    branchCode: p?.branchCode ?? "",
    specialization: p?.specialization ?? "",
    graduationYear: numberToInput(p?.graduationYear ?? new Date().getFullYear() + 1),
    currentSemester: numberToInput(p?.currentSemester),
    cgpa: numberToInput(p?.cgpa),
    class10Percentage: numberToInput(p?.class10Percentage),
    class12Percentage: numberToInput(p?.class12Percentage),
    diplomaPercentage: numberToInput(p?.diplomaPercentage),
    activeBacklogs: numberToInput(p?.activeBacklogs ?? 0),
    historicalBacklogs: numberToInput(p?.historicalBacklogs ?? 0),
  };
}

/**
 * Academic details. Validation rules live in the backend (one source of truth); the form
 * uses native constraints for quick feedback and shows the server's field errors inline.
 * Remount it with a new `key` (e.g. the profile version) to load fresh values.
 */
export function ProfileForm({ initial, submitLabel, onSaved }: ProfileFormProps) {
  const [form, setForm] = useState<FormState>(() => toFormState(initial));
  const branches = useBranches();
  const save = useSaveProfile();
  const toast = useToast();
  const queryClient = useQueryClient();
  const errors = fieldErrorsOf(save.error);
  const thisYear = new Date().getFullYear();

  const set = (key: keyof FormState) => (event: { target: { value: string } }) =>
    setForm((current) => ({ ...current, [key]: event.target.value }));

  const submit = (event: FormEvent) => {
    event.preventDefault();
    const request: ProfileRequest = {
      collegeName: form.collegeName,
      degree: form.degree as DegreeType | "",
      branchCode: form.branchCode,
      specialization: form.specialization.trim() || null,
      graduationYear: parseNumberInput(form.graduationYear),
      currentSemester: parseNumberInput(form.currentSemester),
      cgpa: parseNumberInput(form.cgpa),
      class10Percentage: parseNumberInput(form.class10Percentage),
      class12Percentage: parseNumberInput(form.class12Percentage),
      diplomaPercentage: parseNumberInput(form.diplomaPercentage),
      activeBacklogs: parseNumberInput(form.activeBacklogs),
      historicalBacklogs: parseNumberInput(form.historicalBacklogs),
      version: initial?.version ?? null,
    };
    save.mutate(request, {
      onSuccess: (profile) => {
        toast.success("Academic details saved.");
        onSaved?.(profile);
      },
    });
  };

  return (
    <form onSubmit={submit} className="space-y-6">
      <FormError error={save.error} onReload={() => queryClient.invalidateQueries({ queryKey: queryKeys.profile })} />

      <div className="grid gap-5 sm:grid-cols-2">
        <TextField
          label="College name"
          required
          maxLength={150}
          autoComplete="organization"
          value={form.collegeName}
          onChange={set("collegeName")}
          error={errors.collegeName}
          className="sm:col-span-2"
        />
        <SelectField label="Degree" required value={form.degree} onChange={set("degree")} error={errors.degree}>
          <option value="" disabled>
            Select degree
          </option>
          {DEGREE_TYPES.map((d) => (
            <option key={d.value} value={d.value}>
              {d.label}
            </option>
          ))}
        </SelectField>
        <SelectField
          label="Branch"
          required
          value={form.branchCode}
          onChange={set("branchCode")}
          error={errors.branchCode ?? (branches.isError ? "Couldn't load branches. Refresh to try again." : undefined)}
          disabled={branches.isPending}
        >
          <option value="" disabled>
            {branches.isPending ? "Loading…" : "Select branch"}
          </option>
          {branches.data?.map((b) => (
            <option key={b.code} value={b.code}>
              {b.name}
            </option>
          ))}
        </SelectField>
        <TextField
          label="Specialization"
          maxLength={120}
          placeholder="e.g. Cloud Computing"
          value={form.specialization}
          onChange={set("specialization")}
          error={errors.specialization}
          hint="Optional"
        />
        <div className="grid grid-cols-2 gap-4">
          <TextField
            label="Graduation year"
            required
            type="number"
            inputMode="numeric"
            min={thisYear - 10}
            max={thisYear + 6}
            value={form.graduationYear}
            onChange={set("graduationYear")}
            error={errors.graduationYear}
          />
          <SelectField
            label="Semester"
            required
            value={form.currentSemester}
            onChange={set("currentSemester")}
            error={errors.currentSemester}
          >
            <option value="" disabled>
              —
            </option>
            {Array.from({ length: 12 }, (_, i) => (
              <option key={i + 1} value={i + 1}>
                {i + 1}
              </option>
            ))}
          </SelectField>
        </div>
      </div>

      <fieldset className="space-y-4">
        <legend className="text-sm font-semibold text-slate-900 dark:text-white">Academic scores</legend>
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
          <TextField
            label="CGPA"
            required
            type="number"
            inputMode="decimal"
            step="0.01"
            min={0}
            max={10}
            placeholder="7.42"
            value={form.cgpa}
            onChange={set("cgpa")}
            error={errors.cgpa}
            hint="On a 10-point scale"
          />
          <TextField
            label="Class 10 %"
            required
            type="number"
            inputMode="decimal"
            step="0.01"
            min={0}
            max={100}
            value={form.class10Percentage}
            onChange={set("class10Percentage")}
            error={errors.class10Percentage}
          />
          <TextField
            label="Class 12 %"
            type="number"
            inputMode="decimal"
            step="0.01"
            min={0}
            max={100}
            value={form.class12Percentage}
            onChange={set("class12Percentage")}
            error={errors.class12Percentage}
            hint="Or fill in diploma"
          />
          <TextField
            label="Diploma %"
            type="number"
            inputMode="decimal"
            step="0.01"
            min={0}
            max={100}
            value={form.diplomaPercentage}
            onChange={set("diplomaPercentage")}
            error={errors.diplomaPercentage}
            hint="Lateral entry only"
          />
        </div>
      </fieldset>

      <fieldset className="space-y-4">
        <legend className="text-sm font-semibold text-slate-900 dark:text-white">Backlogs</legend>
        <div className="grid gap-5 sm:grid-cols-2">
          <TextField
            label="Active backlogs"
            required
            type="number"
            inputMode="numeric"
            min={0}
            max={99}
            value={form.activeBacklogs}
            onChange={set("activeBacklogs")}
            error={errors.activeBacklogs}
            hint="Subjects not yet cleared"
          />
          <TextField
            label="Total backlogs ever"
            required
            type="number"
            inputMode="numeric"
            min={0}
            max={99}
            value={form.historicalBacklogs}
            onChange={set("historicalBacklogs")}
            error={errors.historicalBacklogs}
            hint="Including active and cleared ones"
          />
        </div>
      </fieldset>

      <div className="flex justify-end">
        <Button type="submit" loading={save.isPending}>
          {submitLabel}
        </Button>
      </div>
    </form>
  );
}
