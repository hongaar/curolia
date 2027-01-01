import type { LicenseLists } from "@curolia/site/content";
import { lazy, Suspense, useSyncExternalStore } from "react";

const LicensesEntries = lazy(() =>
  import("@/components/about/licenses-entries").then((module) => ({
    default: module.LicensesEntries,
  })),
);

const subscribeToNothing = () => () => {};

/**
 * The generated lists are large, so they load when they are first shown. The
 * server leaves them out, and so does the first render that takes over its HTML.
 */
export function LicenseList({ part }: { part: keyof LicenseLists }) {
  const inBrowser = useSyncExternalStore(
    subscribeToNothing,
    () => true,
    () => false,
  );
  if (!inBrowser) return null;
  return (
    <Suspense fallback={null}>
      <LicensesEntries part={part} />
    </Suspense>
  );
}
