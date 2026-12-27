import { lazy, Suspense } from "react";

const NpmLicensesEntries = lazy(() =>
  import("@/components/about/npm-licenses-entries").then((module) => ({
    default: module.NpmLicensesEntries,
  })),
);

/** The generated licence list is large, so it loads when it is first shown. */
export function NpmLicensesFullList() {
  return (
    <Suspense fallback={null}>
      <NpmLicensesEntries />
    </Suspense>
  );
}
