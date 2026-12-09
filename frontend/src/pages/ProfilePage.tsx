import { useSearchParams } from "react-router";
import { useCareerWeights, usePreferences, useProfile, useStudentSkills } from "../api/queries";
import { PageHeader } from "../components/layout/PageHeader";
import { Alert } from "../components/ui/Alert";
import { Card, CardBody } from "../components/ui/Card";
import { FormSkeleton } from "../components/ui/Skeleton";
import { CareerWeightsForm } from "../features/profile/CareerWeightsForm";
import { PreferencesForm } from "../features/profile/PreferencesForm";
import { ProfileForm } from "../features/profile/ProfileForm";
import { SkillsEditor } from "../features/profile/SkillsEditor";
import { cn } from "../lib/cn";

const TABS = [
  { id: "academics", label: "Academics" },
  { id: "skills", label: "Skills" },
  { id: "preferences", label: "Preferences" },
  { id: "priorities", label: "Career priorities" },
] as const;
type TabId = (typeof TABS)[number]["id"];

export function ProfilePage() {
  const [params, setParams] = useSearchParams();
  const requested = params.get("tab");
  const tab: TabId = TABS.some((t) => t.id === requested) ? (requested as TabId) : "academics";

  return (
    <>
      <PageHeader title="Profile" description="Keep this up to date: eligibility and recommendations are based on it." />

      {/* Tabs are links in the URL (?tab=…), so they work with back/forward and can be shared. */}
      <div role="tablist" aria-label="Profile sections" className="mb-6 flex gap-1 overflow-x-auto border-b border-slate-200 dark:border-slate-800">
        {TABS.map((t) => (
          <button
            key={t.id}
            role="tab"
            type="button"
            id={`tab-${t.id}`}
            aria-selected={tab === t.id}
            aria-controls={`panel-${t.id}`}
            onClick={() => setParams({ tab: t.id }, { replace: true })}
            className={cn(
              "-mb-px whitespace-nowrap border-b-2 px-4 py-2.5 text-sm font-medium transition-colors",
              tab === t.id
                ? "border-brand-600 text-brand-700 dark:border-brand-400 dark:text-brand-300"
                : "border-transparent text-slate-500 hover:text-slate-800 dark:hover:text-slate-200",
            )}
          >
            {t.label}
          </button>
        ))}
      </div>

      <Card role="tabpanel" id={`panel-${tab}`} aria-labelledby={`tab-${tab}`}>
        <CardBody className="py-6">
          {tab === "academics" && <AcademicsPanel />}
          {tab === "skills" && <SkillsPanel />}
          {tab === "preferences" && <PreferencesPanel />}
          {tab === "priorities" && <PrioritiesPanel />}
        </CardBody>
      </Card>
    </>
  );
}

function AcademicsPanel() {
  const profile = useProfile();
  if (profile.isPending) return <FormSkeleton rows={6} />;
  if (profile.isError) return <Alert tone="error">{profile.error.message}</Alert>;
  // key = version: after a save or "Load latest", the form remounts with fresh values.
  return <ProfileForm key={profile.data?.version ?? "new"} initial={profile.data ?? null} submitLabel="Save changes" />;
}

function SkillsPanel() {
  const skills = useStudentSkills();
  if (skills.isPending) return <FormSkeleton rows={3} />;
  if (skills.isError) return <Alert tone="error">{skills.error.message}</Alert>;
  return <SkillsEditor key={skills.dataUpdatedAt} initial={skills.data} submitLabel="Save skills" />;
}

function PreferencesPanel() {
  const preferences = usePreferences();
  if (preferences.isPending) return <FormSkeleton rows={4} />;
  if (preferences.isError) return <Alert tone="error">{preferences.error.message}</Alert>;
  return (
    <PreferencesForm key={preferences.data.version ?? "new"} initial={preferences.data} submitLabel="Save preferences" />
  );
}

function PrioritiesPanel() {
  const weights = useCareerWeights();
  if (weights.isPending) return <FormSkeleton rows={5} />;
  if (weights.isError) return <Alert tone="error">{weights.error.message}</Alert>;
  return <CareerWeightsForm key={weights.data.version ?? "default"} initial={weights.data} />;
}
