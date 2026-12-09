import { toApiError } from "../../api/errors";

export function fieldErrorsOf(error: unknown): Record<string, string> {
  return error ? toApiError(error).fieldErrors : {};
}

