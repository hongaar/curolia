import { shouldReloadForStaleChunk } from "@/lib/reload-on-stale-chunk";
import { CuroliaLoadingSplash } from "@curolia/ui/loading-splash";
import { lazy, Suspense } from "react";

async function loadAppArea() {
  try {
    return await import("@/routes/app-area");
  } catch (error) {
    if (!shouldReloadForStaleChunk(window.sessionStorage, Date.now())) {
      throw error;
    }
    window.location.reload();
    return new Promise<never>(() => {});
  }
}

const AppArea = lazy(() =>
  loadAppArea().then((module) => ({ default: module.AppArea })),
);
const SignedInRoot = lazy(() =>
  loadAppArea().then((module) => ({ default: module.SignedInRoot })),
);

const fallback = <CuroliaLoadingSplash fill statusLabel="Loading" />;

export function LazyAppArea() {
  return (
    <Suspense fallback={fallback}>
      <AppArea />
    </Suspense>
  );
}

export function LazySignedInRoot() {
  return (
    <Suspense fallback={fallback}>
      <SignedInRoot />
    </Suspense>
  );
}
