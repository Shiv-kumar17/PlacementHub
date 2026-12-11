/** 1 LPA (lakh per annum) = ₹1,00,000 = 1,00,00,000 paise. */
export const PAISE_PER_LPA = 10_000_000;

/** Converts a CTC typed in LPA (e.g. 12.5) to integer paise for the API. */
export function lpaToPaise(lpa: number): number {
  return Math.round(lpa * PAISE_PER_LPA);
}

export function paiseToLpa(paise: number): number {
  return paise / PAISE_PER_LPA;
}

/** "₹12.5 LPA". Up to two decimals, no trailing zeros. */
export function formatLpa(paise: number): string {
  const lpa = paiseToLpa(paise);
  return `₹${Number(lpa.toFixed(2)).toLocaleString("en-IN")} LPA`;
}

/** Parses a form input: "" → null, otherwise a finite number (or NaN for garbage). */
export function parseNumberInput(value: string): number | null {
  const trimmed = value.trim();
  if (trimmed === "") return null;
  return Number(trimmed);
}

export function numberToInput(value: number | null | undefined): string {
  return value === null || value === undefined ? "" : String(value);
}

/**
 * Only allows same-app relative paths as post-login redirects. Rejects absolute and
 * protocol-relative URLs ("//evil.com"), which would make `?next=` an open redirect.
 */
export function safeRedirectPath(next: string | null | undefined, fallback = "/app"): string {
  if (!next || !next.startsWith("/") || next.startsWith("//") || next.startsWith("/\\")) return fallback;
  return next;
}

/** "₹25,000" in Indian digit grouping. */
export function formatRupees(paise: number): string {
  return `₹${Math.round(paise / 100).toLocaleString("en-IN")}`;
}

/**
 * Deadlines are shown in India Standard Time, the zone the reader assumes when an email
 * gives none. Without a stated time only the date is shown.
 */
export function formatDeadline(iso: string, timeStated: boolean): string {
  const date = new Date(iso);
  const options: Intl.DateTimeFormatOptions = timeStated
    ? { day: "numeric", month: "short", year: "numeric", hour: "numeric", minute: "2-digit", timeZone: "Asia/Kolkata" }
    : { day: "numeric", month: "short", year: "numeric", timeZone: "Asia/Kolkata" };
  return date.toLocaleString("en-IN", options) + (timeStated ? " IST" : "");
}

/** Whole days from `now` until `iso` (negative when it has passed). */
export function daysUntil(iso: string, now: Date = new Date()): number {
  return Math.ceil((new Date(iso).getTime() - now.getTime()) / 86_400_000);
}

export function initials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  const first = parts[0]?.[0] ?? "";
  const last = parts.length > 1 ? (parts[parts.length - 1]?.[0] ?? "") : "";
  return (first + last).toUpperCase() || "?";
}
