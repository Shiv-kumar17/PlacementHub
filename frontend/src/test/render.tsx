import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render } from "@testing-library/react";
import type { ReactNode } from "react";
import { createMemoryRouter, RouterProvider, type RouteObject } from "react-router";
import { ToastProvider } from "../components/ui/Toast";
import { ThemeProvider } from "../theme/ThemeProvider";

export function testQueryClient() {
  return new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
}

function Providers({ client, children }: { client: QueryClient; children: ReactNode }) {
  return (
    <QueryClientProvider client={client}>
      <ThemeProvider>
        <ToastProvider>{children}</ToastProvider>
      </ThemeProvider>
    </QueryClientProvider>
  );
}

/** Renders a set of routes at `initialPath` with all app providers and a fresh query cache. */
export function renderRoutes(routes: RouteObject[], initialPath: string, client = testQueryClient()) {
  const router = createMemoryRouter(routes, { initialEntries: [initialPath] });
  const utils = render(
    <Providers client={client}>
      <RouterProvider router={router} />
    </Providers>,
  );
  return { ...utils, router, client };
}

/** Renders a single element inside a one-route router (for components using links/navigation). */
export function renderWithProviders(element: ReactNode, client = testQueryClient()) {
  return renderRoutes([{ path: "/", element }], "/", client);
}
