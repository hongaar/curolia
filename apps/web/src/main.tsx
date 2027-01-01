import { bugsinkReactErrorHandler, initBugsink } from "@/lib/bugsink";
import { HYDRATE_ATTRIBUTE } from "@/lib/hydrate-attribute";
import { syncMapRouteDocumentClass } from "@/lib/map-chrome";
import { installNativeShareReceiver } from "@/lib/native-share";
import { initPerfProbe } from "@/lib/perf-probe";
import { syncStackChromeDocumentClass } from "@/lib/stack-chrome";
import { mayHaveSession } from "@/lib/stored-session";
import { initUmami } from "@/lib/umami";
import { Capacitor } from "@capacitor/core";
import "@curolia/ui/styles";
import { QueryClient } from "@tanstack/react-query";
import { createRoot, hydrateRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import { registerSW } from "virtual:pwa-register";
// Last, after the global styles: earlier, the build splits the first load into
// more files and puts the styles of components ahead of the global ones.
import { AppRoot } from "./app-root.tsx";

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
  <AppRoot
    queryClient={queryClient}
    router={(routes) => <BrowserRouter>{routes}</BrowserRouter>}
  />
);

const onReactError = bugsinkReactErrorHandler();
const rootOptions = {
  onCaughtError: onReactError,
  onUncaughtError: onReactError,
  onRecoverableError: onReactError,
};

// Blog, pin and profile pages come with a simpler page for crawlers, and a
// signed-in visitor does not get the landing page: there React starts over.
const signedInHome = window.location.pathname === "/" && mayHaveSession();
if (rootEl.hasAttribute(HYDRATE_ATTRIBUTE) && !signedInHome) {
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
