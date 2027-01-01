import { lazy, Suspense, useSyncExternalStore } from "react";

const NpmLicensesEntries = lazy(() =>
  import("@/components/about/npm-licenses-entries").then((module) => ({
    default: module.NpmLicensesEntries,
  })),
);

const subscribeToNothing = () => () => {};

/**
 * The generated licence list is large, so it loads when it is first shown. The
 * server leaves it out, and so does the first render that takes over its HTML.
 */
export function NpmLicensesFullList() {
  const inBrowser = useSyncExternalStore(
    subscribeToNothing,
    () => true,
    () => false,
  );
  if (!inBrowser) return null;
  return (
    <Suspense fallback={null}>
      <NpmLicensesEntries />
    </Suspense>
  );
}
