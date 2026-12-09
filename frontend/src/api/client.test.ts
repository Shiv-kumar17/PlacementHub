import type { AxiosAdapter, InternalAxiosRequestConfig } from "axios";
import { AxiosError } from "axios";
import { afterEach, beforeEach, describe, expect, it } from "vitest";
import { api, ensureCsrfToken } from "./client";
import { ApiError } from "./errors";

type Reply = { status: number; data?: unknown };

/** Fake transport: records each request and answers from a queue, so no network is used. */
function fakeServer(replies: Reply[]) {
  const calls: string[] = [];
  const adapter: AxiosAdapter = async (config: InternalAxiosRequestConfig) => {
    calls.push(`${(config.method ?? "get").toUpperCase()} ${config.url}`);
    const reply = replies.shift() ?? { status: 200 };
    const response = { data: reply.data, status: reply.status, statusText: "", headers: {}, config };
    if (reply.status >= 400) {
      throw new AxiosError("fail", String(reply.status), config, null, response);
    }
    return response;
  };
  return { adapter, calls };
}

describe("api client", () => {
  const originalAdapter = api.defaults.adapter;

  beforeEach(async () => {
    // Reset the cached CSRF promise between tests.
    api.defaults.adapter = fakeServer([{ status: 204 }]).adapter;
    await ensureCsrfToken(true);
  });

  afterEach(() => {
    api.defaults.adapter = originalAdapter;
  });

  it("fetches the CSRF cookie before the first state-changing request, once", async () => {
    const server = fakeServer([{ status: 204 }, { status: 200 }, { status: 200 }]);
    api.defaults.adapter = server.adapter;
    await ensureCsrfToken(true);
    await api.post("/auth/login", {});
    await api.put("/me/profile", {});
    expect(server.calls).toEqual(["GET /auth/csrf", "POST /auth/login", "PUT /me/profile"]);
  });

  it("refreshes the CSRF token and retries once after a 403", async () => {
    const server = fakeServer([{ status: 403 }, { status: 204 }, { status: 200, data: { ok: true } }]);
    api.defaults.adapter = server.adapter;
    const response = await api.put("/me/skills", {});
    expect(response.data).toEqual({ ok: true });
    expect(server.calls).toEqual(["PUT /me/skills", "GET /auth/csrf", "PUT /me/skills"]);
  });

  it("does not retry a 403 more than once", async () => {
    const server = fakeServer([{ status: 403 }, { status: 204 }, { status: 403 }]);
    api.defaults.adapter = server.adapter;
    await expect(api.put("/me/skills", {})).rejects.toMatchObject({ status: 403 });
    expect(server.calls).toHaveLength(3);
  });

  it("turns Problem Details into an ApiError with field errors", async () => {
    api.defaults.adapter = fakeServer([
      {
        status: 400,
        data: {
          type: "urn:placementhub:problem:validation",
          title: "Validation failed",
          detail: "One or more fields are invalid.",
          requestId: "req-123",
          errors: [
            { field: "cgpa", message: "must be between 0.00 and 10.00" },
            { field: "skills[2].name", message: "'Klingon' is not in the skills list" },
          ],
        },
      },
    ]).adapter;

    const error = await api.get("/me/profile").catch((e: unknown) => e);
    expect(error).toBeInstanceOf(ApiError);
    const apiError = error as ApiError;
    expect(apiError.status).toBe(400);
    expect(apiError.isValidation).toBe(true);
    expect(apiError.requestId).toBe("req-123");
    expect(apiError.fieldErrors).toEqual({
      cgpa: "must be between 0.00 and 10.00",
      "skills[2].name": "'Klingon' is not in the skills list",
    });
  });

  it("reports network failures with status 0 and a friendly message", async () => {
    api.defaults.adapter = async (config) => {
      throw new AxiosError("Network Error", "ERR_NETWORK", config);
    };
    const error = (await api.get("/auth/me").catch((e: unknown) => e)) as ApiError;
    expect(error.status).toBe(0);
    expect(error.message).toMatch(/can't reach/i);
  });
});
