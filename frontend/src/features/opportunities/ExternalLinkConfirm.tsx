import { ExternalLink, TriangleAlert } from "lucide-react";
import { useState } from "react";
import { buttonClasses } from "../../components/ui/buttonClasses";
import { Button } from "../../components/ui/Button";

/**
 * Links from emails are untrusted (docs/SECURITY.md §6.5): show the full address and ask
 * before opening it. Opened in a new tab without referrer or window access.
 */
export function ExternalLinkConfirm({ url, label = "Open registration link" }: { url: string; label?: string }) {
  const [confirming, setConfirming] = useState(false);
  let host = url;
  try {
    host = new URL(url).host;
  } catch {
    // keep the raw text; the server only stores http(s) URLs anyway
  }

  if (!confirming) {
    return (
      <Button variant="secondary" size="sm" icon={<ExternalLink className="size-4" />} onClick={() => setConfirming(true)}>
        {label}
      </Button>
    );
  }
  return (
    <div className="space-y-3 rounded-lg border border-amber-200 bg-amber-50 p-3 text-sm dark:border-amber-900 dark:bg-amber-950/50">
      <p className="flex gap-2 text-amber-900 dark:text-amber-200">
        <TriangleAlert className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
        <span>
          This link came from an email. Check it goes where you expect (<strong>{host}</strong>) before entering any details.
        </span>
      </p>
      <p className="break-all rounded bg-white px-2 py-1 font-mono text-xs text-slate-700 dark:bg-slate-900 dark:text-slate-300">
        {url}
      </p>
      <div className="flex gap-2">
        <a
          href={url}
          target="_blank"
          rel="noopener noreferrer nofollow"
          className={buttonClasses("primary", "sm")}
          onClick={() => setConfirming(false)}
        >
          Open link
        </a>
        <Button variant="ghost" size="sm" onClick={() => setConfirming(false)}>
          Cancel
        </Button>
      </div>
    </div>
  );
}
