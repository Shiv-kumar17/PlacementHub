import axios, { type InternalAxiosRequestConfig } from "axios";
import { toApiError } from "./errors";

/**
 * The single HTTP client. Session cookie + CSRF token, no tokens in JavaScript
 * (docs/SECURITY.md §2 and §4):
 * - the backend sets an HttpOnly SESSION cookie we never touch;
 * - for POST/PUT/PATCH/DELETE, Axios copies the XSRF-TOKEN cookie into the
 *   X-XSRF-TOKEN header (same-origin only, thanks to the dev proxy / reverse proxy).
 */
export const api = axios.create({
  baseURL: "/api/v1",
  withCredentials: true,
  xsrfCookieName: "XSRF-TOKEN",
  xsrfHeaderName: "X-XSRF-TOKEN",
  timeout: 20_000,
  headers: { Accept: "application/json" },
});

const SAFE_METHODS = new Set(["GET", "HEAD", "OPTIONS"]);
let csrfReady: Promise<void> | null = null;

/**
 * Makes sure the XSRF-TOKEN cookie exists. The backend rotates the token at login,
 * registration and logout, so callers pass `force = true` after those.
 */
export function ensureCsrfToken(force = false): Promise<void> {
  if (force || !csrfReady) {
    csrfReady = api
      .get("/auth/csrf")
      .then(() => undefined)
      .catch((error: unknown) => {
        csrfReady = null;
        throw error;
      });
  }
  return csrfReady;
}

type RetriableConfig = InternalAxiosRequestConfig & { _csrfRetried?: boolean };

api.interceptors.request.use(async (config) => {
  const method = (config.method ?? "get").toUpperCase();
  if (!SAFE_METHODS.has(method)) {
    await ensureCsrfToken();
  }
  return config;
});

api.interceptors.response.use(undefined, async (error: unknown) => {
  // A 403 on a state-changing call is most likely a stale CSRF token (e.g. the
  // session expired in another tab). Refresh it once and retry; never loop.
  if (axios.isAxiosError(error) && error.response?.status === 403 && error.config) {
    const config = error.config as RetriableConfig;
    const method = (config.method ?? "get").toUpperCase();
    if (!SAFE_METHODS.has(method) && !config._csrfRetried) {
      config._csrfRetried = true;
      await ensureCsrfToken(true);
      return api.request(config);
    }
  }
  return Promise.reject(toApiError(error));
});
