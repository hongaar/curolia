import {
  OpenSourceLicensesSummaryContent,
  type LicenseLists,
} from "../content/legal-content";
import { MarketingDocumentPage } from "../shell/marketing-shell";

export function OpenSourceLicensesPageContent({
  logoSrc = "/icon.png",
  licenseLists,
}: {
  logoSrc?: string;
  licenseLists: LicenseLists;
}) {
  return (
    <MarketingDocumentPage title="Open source licenses" logoSrc={logoSrc}>
      <OpenSourceLicensesSummaryContent licenseLists={licenseLists} />
    </MarketingDocumentPage>
  );
}
