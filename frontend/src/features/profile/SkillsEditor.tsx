import { Plus, Search, X } from "lucide-react";
import { useId, useState, type FormEvent, type KeyboardEvent, type ReactNode } from "react";
import { useSaveSkills, useSkillSearch } from "../../api/queries";
import type { SkillEntry, StudentSkill } from "../../api/types";
import { Badge } from "../../components/ui/Badge";
import { Button } from "../../components/ui/Button";
import { controlClasses } from "../../components/ui/controlClasses";
import { Spinner } from "../../components/ui/Spinner";
import { useToast } from "../../components/ui/Toast";
import { useDebouncedValue } from "../../lib/useDebouncedValue";
import { FormError } from "./FormError";
import { fieldErrorsOf } from "./fieldErrors";

const LEVELS = ["Beginner", "Basic", "Intermediate", "Advanced", "Expert"] as const;
const MAX_SKILLS = 100;

interface SkillsEditorProps {
  initial: StudentSkill[];
  submitLabel: string;
  onSaved?: () => void;
  secondaryAction?: ReactNode;
}

/**
 * Pick skills from the shared dictionary (with autocomplete) and rate them 1–5.
 * Free text is not accepted: company requirements use the same dictionary, so only
 * dictionary skills can be matched against them later.
 */
export function SkillsEditor({ initial, submitLabel, onSaved, secondaryAction }: SkillsEditorProps) {
  const [skills, setSkills] = useState<SkillEntry[]>(() =>
    initial.map((s) => ({ name: s.name, proficiency: s.proficiency })),
  );
  const [query, setQuery] = useState("");
  const debounced = useDebouncedValue(query, 250);
  const search = useSkillSearch(debounced);
  const save = useSaveSkills();
  const toast = useToast();
  const errors = fieldErrorsOf(save.error);
  const searchId = useId();

  const chosen = new Set(skills.map((s) => s.name.toLowerCase()));
  const suggestions = (search.data ?? []).filter((s) => !chosen.has(s.name.toLowerCase())).slice(0, 8);

  const add = (name: string) => {
    if (chosen.has(name.toLowerCase()) || skills.length >= MAX_SKILLS) return;
    setSkills((current) => [...current, { name, proficiency: 3 }]);
    setQuery("");
  };

  const onSearchKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === "Enter") {
      event.preventDefault();
      const first = suggestions[0];
      if (first) add(first.name);
    }
  };

  const submit = (event: FormEvent) => {
    event.preventDefault();
    save.mutate(skills, {
      onSuccess: () => {
        toast.success("Skills saved.");
        onSaved?.();
      },
    });
  };

  const showSuggestions = query.trim().length > 0;

  return (
    <form onSubmit={submit} className="space-y-5">
      <FormError error={save.error} />

      <div className="space-y-1.5">
        <label htmlFor={searchId} className="block text-sm font-medium text-slate-700 dark:text-slate-300">
          Add a skill
        </label>
        <div className="relative">
          <Search className="pointer-events-none absolute left-3 top-2.5 size-4 text-slate-400" aria-hidden="true" />
          <input
            id={searchId}
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            onKeyDown={onSearchKeyDown}
            placeholder="Search: Java, React, DSA, SQL…"
            className={`${controlClasses(false)} pl-9`}
            autoComplete="off"
            maxLength={80}
          />
        </div>
        {showSuggestions && (
          <div className="flex min-h-8 flex-wrap items-center gap-2 pt-1" aria-live="polite">
            {search.isFetching && <Spinner className="size-4 text-slate-400" label="Searching" />}
            {!search.isFetching && debounced === query && suggestions.length === 0 && (
              <p className="text-sm text-slate-500">No matching skill in the list.</p>
            )}
            {suggestions.map((s) => (
              <button
                key={s.name}
                type="button"
                onClick={() => add(s.name)}
                className="inline-flex items-center gap-1 rounded-full border border-slate-300 px-3 py-1 text-sm text-slate-700 hover:border-brand-400 hover:bg-brand-50 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-brand-950"
              >
                <Plus className="size-3.5" aria-hidden="true" />
                {s.name}
              </button>
            ))}
          </div>
        )}
      </div>

      {skills.length === 0 ? (
        <p className="rounded-lg border border-dashed border-slate-300 px-4 py-6 text-center text-sm text-slate-500 dark:border-slate-700">
          No skills added yet. Search above to add your first one.
        </p>
      ) : (
        <ul className="divide-y divide-slate-200 rounded-lg border border-slate-200 dark:divide-slate-800 dark:border-slate-800">
          {skills.map((skill, index) => {
            const error = errors[`skills[${index}].name`] ?? errors[`skills[${index}].proficiency`];
            return (
              <li key={skill.name} className="flex flex-wrap items-center gap-3 px-4 py-2.5">
                <span className="min-w-0 flex-1 truncate text-sm font-medium text-slate-900 dark:text-slate-100">
                  {skill.name}
                </span>
                {error && <Badge tone="danger">{error}</Badge>}
                <label className="sr-only" htmlFor={`level-${index}`}>
                  Proficiency in {skill.name}
                </label>
                <select
                  id={`level-${index}`}
                  value={skill.proficiency}
                  onChange={(e) =>
                    setSkills((current) =>
                      current.map((s, i) => (i === index ? { ...s, proficiency: Number(e.target.value) } : s)),
                    )
                  }
                  className="rounded-md border border-slate-300 bg-white px-2 py-1 text-sm dark:border-slate-700 dark:bg-slate-900"
                >
                  {LEVELS.map((label, i) => (
                    <option key={label} value={i + 1}>
                      {i + 1} · {label}
                    </option>
                  ))}
                </select>
                <button
                  type="button"
                  onClick={() => setSkills((current) => current.filter((_, i) => i !== index))}
                  className="grid size-8 place-items-center rounded-md text-slate-400 hover:bg-slate-100 hover:text-rose-600 dark:hover:bg-slate-800"
                  aria-label={`Remove ${skill.name}`}
                >
                  <X className="size-4" />
                </button>
              </li>
            );
          })}
        </ul>
      )}

      <div className="flex flex-wrap items-center justify-end gap-3">
        {secondaryAction}
        <Button type="submit" loading={save.isPending}>
          {submitLabel}
        </Button>
      </div>
    </form>
  );
}
