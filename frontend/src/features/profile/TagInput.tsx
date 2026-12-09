import { X } from "lucide-react";
import { useId, useState, type KeyboardEvent } from "react";
import { cn } from "../../lib/cn";

interface TagInputProps {
  label: string;
  values: string[];
  onChange: (values: string[]) => void;
  placeholder?: string;
  max?: number;
  maxLength?: number;
  hint?: string;
  error?: string;
}

/** Type and press Enter or comma to add; Backspace on an empty input removes the last tag. */
export function TagInput({ label, values, onChange, placeholder, max = 10, maxLength = 80, hint, error }: TagInputProps) {
  const [draft, setDraft] = useState("");
  const id = useId();
  const full = values.length >= max;

  const commit = () => {
    const value = draft.trim().replace(/\s+/g, " ");
    if (!value || full) return;
    if (!values.some((v) => v.toLowerCase() === value.toLowerCase())) onChange([...values, value]);
    setDraft("");
  };

  const onKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === "Enter" || event.key === ",") {
      event.preventDefault();
      commit();
    } else if (event.key === "Backspace" && draft === "" && values.length > 0) {
      onChange(values.slice(0, -1));
    }
  };

  return (
    <div className="space-y-1.5">
      <label htmlFor={id} className="block text-sm font-medium text-slate-700 dark:text-slate-300">
        {label}
      </label>
      <div
        className={cn(
          "flex min-h-10 flex-wrap items-center gap-1.5 rounded-lg border bg-white px-2 py-1.5 focus-within:ring-2 dark:bg-slate-900",
          error
            ? "border-rose-400 focus-within:ring-rose-500/30"
            : "border-slate-300 focus-within:border-brand-500 focus-within:ring-brand-500/30 dark:border-slate-700",
        )}
      >
        {values.map((value) => (
          <span
            key={value}
            className="inline-flex items-center gap-1 rounded-md bg-brand-50 px-2 py-0.5 text-sm text-brand-800 dark:bg-brand-950 dark:text-brand-200"
          >
            {value}
            <button
              type="button"
              onClick={() => onChange(values.filter((v) => v !== value))}
              className="rounded text-brand-500 hover:text-brand-800 dark:hover:text-white"
              aria-label={`Remove ${value}`}
            >
              <X className="size-3.5" />
            </button>
          </span>
        ))}
        <input
          id={id}
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          onKeyDown={onKeyDown}
          onBlur={commit}
          disabled={full}
          maxLength={maxLength}
          placeholder={full ? `Maximum ${max}` : placeholder}
          aria-describedby={`${id}-help`}
          aria-invalid={error ? true : undefined}
          className="min-w-32 flex-1 bg-transparent px-1 py-0.5 text-sm outline-none placeholder:text-slate-400 disabled:cursor-not-allowed"
        />
      </div>
      <p id={`${id}-help`} className={cn("text-xs", error ? "text-rose-600" : "text-slate-500 dark:text-slate-400")}>
        {error ?? hint ?? `Press Enter to add. Up to ${max}.`}
      </p>
    </div>
  );
}
