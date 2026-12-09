import { Monitor, Moon, Sun } from "lucide-react";
import { useCurrentUser } from "../api/queries";
import { PageHeader } from "../components/layout/PageHeader";
import { Badge } from "../components/ui/Badge";
import { Card, CardBody, CardHeader } from "../components/ui/Card";
import { cn } from "../lib/cn";
import { useTheme, type ThemePreference } from "../theme/ThemeProvider";

const themes: { value: ThemePreference; label: string; icon: typeof Sun }[] = [
  { value: "light", label: "Light", icon: Sun },
  { value: "dark", label: "Dark", icon: Moon },
  { value: "system", label: "System", icon: Monitor },
];

export function SettingsPage() {
  const { preference, setPreference } = useTheme();
  const { data: user } = useCurrentUser();

  return (
    <>
      <PageHeader title="Settings" />
      <div className="space-y-6">
        <Card>
          <CardHeader title="Appearance" description="Saved on this device." />
          <CardBody>
            <fieldset>
              <legend className="sr-only">Theme</legend>
              <div className="grid max-w-md grid-cols-3 gap-3">
                {themes.map(({ value, label, icon: Icon }) => (
                  <label
                    key={value}
                    className={cn(
                      "flex cursor-pointer flex-col items-center gap-2 rounded-lg border px-3 py-4 text-sm font-medium has-[:focus-visible]:ring-2 has-[:focus-visible]:ring-brand-500",
                      preference === value
                        ? "border-brand-500 bg-brand-50 text-brand-700 dark:bg-brand-950 dark:text-brand-200"
                        : "border-slate-200 text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800",
                    )}
                  >
                    <input
                      type="radio"
                      name="theme"
                      value={value}
                      checked={preference === value}
                      onChange={() => setPreference(value)}
                      className="sr-only"
                    />
                    <Icon className="size-5" aria-hidden="true" />
                    {label}
                  </label>
                ))}
              </div>
            </fieldset>
          </CardBody>
        </Card>

        <Card>
          <CardHeader title="Account" />
          <CardBody>
            <dl className="grid gap-4 text-sm sm:grid-cols-2">
              <div>
                <dt className="text-slate-500 dark:text-slate-400">Name</dt>
                <dd className="mt-1 font-medium text-slate-900 dark:text-white">{user?.fullName}</dd>
              </div>
              <div>
                <dt className="text-slate-500 dark:text-slate-400">Email</dt>
                <dd className="mt-1 font-medium text-slate-900 dark:text-white">{user?.email}</dd>
              </div>
            </dl>
          </CardBody>
        </Card>

        <Card>
          <CardHeader title="Gmail connection" action={<Badge>Phase 2</Badge>} />
          <CardBody>
            <p className="text-sm text-slate-600 dark:text-slate-400">
              Read-only Gmail connection, sync settings and data export/deletion will live here.
            </p>
          </CardBody>
        </Card>
      </div>
    </>
  );
}
