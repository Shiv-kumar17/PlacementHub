import type { Verdict } from "../../api/types";
import { Badge } from "../../components/ui/Badge";
import { VERDICT_META } from "./labels";

export function VerdictBadge({ verdict }: { verdict: Verdict | null | undefined }) {
  if (!verdict) return <Badge>Not checked</Badge>;
  const meta = VERDICT_META[verdict];
  return <Badge tone={meta.tone}>{meta.label}</Badge>;
}
