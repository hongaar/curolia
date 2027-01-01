import { shouldReloadForStaleChunk } from "@/lib/reload-on-stale-chunk";
import { CuroliaLoadingSplash } from "@curolia/ui/loading-splash";
import { lazy, Suspense, useState } from "react";

/** The app's code, once it has arrived. */
let loaded: typeof import("@/routes/app-area") | null = null;

async function loadAppArea() {
  try {
    loaded = await import("@/routes/app-area");
    return loaded;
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

// Going from `/` to the map, the code is there already. Asking for it with `lazy` again would
// put the loading screen back for a moment, so what has arrived is used directly. Each stays
// with its first choice, because another component would start the whole area anew.

export function LazyAppArea() {
  const [Area] = useState(() => loaded?.AppArea ?? AppArea);
  return (
    <Suspense fallback={fallback}>
      <Area />
    </Suspense>
  );
}

export function LazySignedInRoot() {
  const [Root] = useState(() => loaded?.SignedInRoot ?? SignedInRoot);
  return (
    <Suspense fallback={fallback}>
      <Root />
    </Suspense>
  );
}
