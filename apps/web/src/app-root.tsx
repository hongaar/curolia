import App from "@/App";
import { reportAppError } from "@/lib/bugsink";
import { AuthProvider } from "@/providers/auth-provider";
import { ErrorBoundary } from "@curolia/ui/error-boundary";
import { Toaster } from "@curolia/ui/sonner";
import { QueryClientProvider, type QueryClient } from "@tanstack/react-query";
import { ThemeProvider } from "next-themes";
import { StrictMode, type ReactNode } from "react";

/**
 * The whole app around its router. The server renders the public pages with
 * this same tree: React only takes over server HTML that matches exactly.
 */
export function AppRoot({
  queryClient,
  router,
}: {
  queryClient: QueryClient;
  /** Puts a browser or server router around the routes. */
  router: (routes: ReactNode) => ReactNode;
}) {
  return (
    <StrictMode>
      <QueryClientProvider client={queryClient}>
        <ThemeProvider attribute="class" defaultTheme="system" enableSystem>
          <AuthProvider>
            {router(
              <ErrorBoundary
                showErrorDetails={import.meta.env.DEV}
                onError={(error, errorInfo) => {
                  reportAppError(error, errorInfo, "Unhandled app error");
                }}
              >
                <App />
              </ErrorBoundary>,
            )}
            <Toaster />
          </AuthProvider>
        </ThemeProvider>
      </QueryClientProvider>
    </StrictMode>
  );
}
