import {
  bugsinkReactErrorHandler,
  initBugsink,
  reportAppError,
} from "@/lib/bugsink";
import { syncMapRouteDocumentClass } from "@/lib/map-chrome";
import { installNativeShareReceiver } from "@/lib/native-share";
import { initPerfProbe } from "@/lib/perf-probe";
import { syncStackChromeDocumentClass } from "@/lib/stack-chrome";
import { initUmami } from "@/lib/umami";
import { AuthProvider } from "@/providers/auth-provider";
import { Capacitor } from "@capacitor/core";
import { ErrorBoundary } from "@curolia/ui/error-boundary";
import { Toaster } from "@curolia/ui/sonner";
import "@curolia/ui/styles";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { ThemeProvider } from "next-themes";
import { StrictMode } from "react";
import { createRoot, hydrateRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import { registerSW } from "virtual:pwa-register";
import App from "./App.tsx";

if (Capacitor.isNativePlatform()) {
  document.documentElement.classList.add("native-app");
  installNativeShareReceiver();
}

syncMapRouteDocumentClass();
syncStackChromeDocumentClass();

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      retry: 1,
    },
  },
});

if (import.meta.env.DEV) {
  // A service worker left on this origin (preview/e2e build on the same port)
  // serves cached scripts/styles (StaleWhileRevalidate) and masks HMR edits.
  void navigator.serviceWorker
    ?.getRegistrations()
    .then((regs) => Promise.all(regs.map((r) => r.unregister())));
  void globalThis.caches
    ?.keys()
    .then((keys) => Promise.all(keys.map((k) => caches.delete(k))));
} else {
  registerSW({ immediate: true });
}
initBugsink();
initUmami();
initPerfProbe();

const rootEl = document.getElementById("root");
if (!rootEl) {
  throw new Error("Missing #root element");
}

const app = (
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <ThemeProvider attribute="class" defaultTheme="system" enableSystem>
        <AuthProvider>
          <BrowserRouter>
            <ErrorBoundary
              showErrorDetails={import.meta.env.DEV}
              onError={(error, errorInfo) => {
                reportAppError(error, errorInfo, "Unhandled app error");
              }}
            >
              <App />
            </ErrorBoundary>
          </BrowserRouter>
          <Toaster />
        </AuthProvider>
      </ThemeProvider>
    </QueryClientProvider>
  </StrictMode>
);

const rootOptions = {
  onCaughtError: bugsinkReactErrorHandler(),
  onUncaughtError: bugsinkReactErrorHandler(),
  onRecoverableError: bugsinkReactErrorHandler(),
};

if (rootEl.hasChildNodes()) {
  hydrateRoot(rootEl, app, rootOptions);
} else {
  createRoot(rootEl, rootOptions).render(app);
}
if (Capacitor.getPlatform() === "android") {
  // Loaded apart, so that it adds nothing to the first load of the website.
  void import("@/lib/native-launch").then(({ finishLaunchWhenReady }) =>
    finishLaunchWhenReady(rootEl),
  );
}
