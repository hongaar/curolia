import { LicenseList } from "@/components/about/license-list";
import type { LicenseLists } from "@curolia/site/content";

export const licenseLists: LicenseLists = {
  website: <LicenseList part="website" />,
  android: <LicenseList part="android" />,
  ios: <LicenseList part="ios" />,
  server: <LicenseList part="server" />,
};
