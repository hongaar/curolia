import { licenseLists } from "@/components/about/license-lists";
import { OpenSourceLicensesPageContent } from "@curolia/site/pages";

export function OpenSourceLicensesPage() {
  return <OpenSourceLicensesPageContent licenseLists={licenseLists} />;
}
