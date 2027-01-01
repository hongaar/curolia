import { LICENSES } from "@/generated/licenses.gen";
import { LicensesList } from "@curolia/ui/about-dialog";

export function LicensesEntries({ part }: { part: keyof typeof LICENSES }) {
  return <LicensesList entries={LICENSES[part]} />;
}
