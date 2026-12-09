import { Monitor, Moon, Sun } from "lucide-react";
import { useTheme, type ThemePreference } from "../../theme/ThemeProvider";

const order: ThemePreference[] = ["light", "dark", "system"];
const labels: Record<ThemePreference, string> = { light: "Light", dark: "Dark", system: "System" };

/** Cycles light → dark → system. The label says what is active, for screen readers too. */
export function ThemeToggle() {
  const { preference, setPreference } = useTheme();
  const next = order[(order.indexOf(preference) + 1) % order.length] ?? "system";
  const Icon = preference === "light" ? Sun : preference === "dark" ? Moon : Monitor;
  return (
    <button
      type="button"
      onClick={() => setPreference(next)}
      className="grid size-9 place-items-center rounded-lg text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
      aria-label={`Theme: ${labels[preference]}. Switch to ${labels[next]}`}
      title={`Theme: ${labels[preference]}`}
    >
      <Icon className="size-5" aria-hidden="true" />
    </button>
  );
}
