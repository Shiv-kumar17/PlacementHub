import { isAxiosError } from "axios";

/** One field problem from the backend's Problem Details `errors` array. */
export interface FieldIssue {
  field: string;
  message: string;
}

/**
 * A failed API call, normalised from the backend's RFC 9457 Problem Details
 * (docs/API.md §3) so components never have to dig through Axios internals.
 */
export class ApiError extends Error {
  readonly status: number;
  readonly type: string;
  readonly title: string;
  /** Field path (e.g. "cgpa", "skills[2].name") → message, for showing under inputs. */
  readonly fieldErrors: Record<string, string>;
  readonly requestId?: string;

  constructor(init: {
    status: number;
    type?: string;
    title?: string;
    detail: string;
    fieldErrors?: Record<string, string>;
    requestId?: string;
  }) {
    super(init.detail);
    this.name = "ApiError";
    this.status = init.status;
    this.type = init.type ?? "about:blank";
    this.title = init.title ?? "Request failed";
    this.fieldErrors = init.fieldErrors ?? {};
    this.requestId = init.requestId;
  }

  get isValidation(): boolean {
    return this.status === 400 && Object.keys(this.fieldErrors).length > 0;
  }
}

interface ProblemBody {
  type?: unknown;
  title?: unknown;
  detail?: unknown;
  requestId?: unknown;
  errors?: unknown;
}

const asString = (value: unknown): string | undefined => (typeof value === "string" ? value : undefined);

/** Converts anything thrown by an API call into an {@link ApiError}. */
export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) return error;

  if (isAxiosError(error)) {
    if (!error.response) {
      return new ApiError({
        status: 0,
        title: "Network error",
        detail: "Can't reach PlacementHub. Check your connection and try again.",
      });
    }
    const status = error.response.status;
    const body = (typeof error.response.data === "object" && error.response.data !== null
      ? error.response.data
      : {}) as ProblemBody;

    const fieldErrors: Record<string, string> = {};
    if (Array.isArray(body.errors)) {
      for (const item of body.errors as FieldIssue[]) {
        if (item && typeof item.field === "string" && typeof item.message === "string" && !fieldErrors[item.field]) {
          fieldErrors[item.field] = item.message;
        }
      }
    }
    return new ApiError({
      status,
      type: asString(body.type),
      title: asString(body.title),
      detail: asString(body.detail) ?? defaultMessage(status),
      fieldErrors,
      requestId: asString(body.requestId),
    });
  }

  return new ApiError({ status: 0, detail: "Something unexpected went wrong." });
}

function defaultMessage(status: number): string {
  if (status === 401) return "Please sign in to continue.";
  if (status === 403) return "You don't have permission to do that.";
  if (status === 404) return "Not found.";
  if (status === 429) return "Too many attempts. Please wait a minute and try again.";
  if (status >= 500) return "The server had a problem. Please try again shortly.";
  return "The request could not be completed.";
}
