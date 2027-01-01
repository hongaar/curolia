import type { LicenseLists } from "@curolia/site/content";
import { lazy, Suspense } from "react";

const LicensesEntries = lazy(() =>
  import("@/components/about/licenses-entries").then((module) => ({
    default: module.LicensesEntries,
  })),
);

/** The generated lists are large, so they load when they are first shown. */
export function LicenseList({ part }: { part: keyof LicenseLists }) {
  return (
    <Suspense fallback={null}>
      <LicensesEntries part={part} />
    </Suspense>
  );
}
