import { MutationCache, QueryCache, QueryClient } from "@tanstack/react-query";
import { ApiError } from "./errors";
import { queryKeys } from "./queries";

/**
 * The app's QueryClient.
 *
 * - Retries only transient failures (network, 5xx); a 4xx won't fix itself.
 * - Any 401 means the server no longer knows this browser (session expired, server
 *   restarted, signed out in another tab). We then mark the user as signed out, and
 *   RequireAuth redirects to /login?next=<current page> instead of leaving the student on a
 *   page where every save fails.
 */
export function createQueryClient(): QueryClient {
  const client: QueryClient = new QueryClient({
    queryCache: new QueryCache({ onError: (error) => handleUnauthorized(client, error) }),
    mutationCache: new MutationCache({ onError: (error) => handleUnauthorized(client, error) }),
    defaultOptions: {
      queries: {
        staleTime: 30_000,
        refetchOnWindowFocus: false,
        retry: (failureCount, error) =>
          failureCount < 2 && (!(error instanceof ApiError) || error.status === 0 || error.status >= 500),
      },
      mutations: { retry: false },
    },
  });
  return client;
}

function handleUnauthorized(client: QueryClient, error: unknown) {
  if (error instanceof ApiError && error.status === 401 && client.getQueryData(queryKeys.me)) {
    client.setQueryData(queryKeys.me, null);
  }
}
