import { cn } from "../../lib/cn";

export const controlClasses = (invalid: boolean) =>
  cn(
    "block w-full rounded-lg border bg-white px-3 py-2 text-sm text-slate-900 shadow-xs transition-colors",
    "placeholder:text-slate-400 disabled:cursor-not-allowed disabled:bg-slate-100",
    "dark:bg-slate-900 dark:text-slate-100 dark:placeholder:text-slate-500 dark:disabled:bg-slate-800",
    "focus:outline-none focus:ring-2",
    invalid
      ? "border-rose-400 focus:border-rose-500 focus:ring-rose-500/30 dark:border-rose-500"
      : "border-slate-300 focus:border-brand-500 focus:ring-brand-500/30 dark:border-slate-700",
  );

