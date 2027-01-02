import type { NativeScreenParams } from "@/lib/native-screen";
import { publicApiBaseUrl } from "@/lib/public-api";
import {
  contactPage,
  describeEndpoint,
  endpointsByTag,
  openSourcePage,
  privacyPage,
  termsPage,
} from "@curolia/site/content";

export type NativePage =
  "contact" | "privacy" | "terms" | "openSource" | "developers" | "licenses";

/** What the Android app's own screens of the small pages show. */
export async function nativePageParams(
  page: NativePage,
): Promise<NativeScreenParams> {
  switch (page) {
    case "contact":
      return {
        title: contactPage.title,
        body: [
          contactPage.lead,
          `[${contactPage.email}](mailto:${contactPage.email})`,
          contactPage.note ?? "",
        ].join("\n\n"),
      };
    case "privacy":
      return { title: privacyPage.title, body: privacyPage.body };
    case "terms":
      return { title: termsPage.title, body: termsPage.body };
    case "openSource":
      return { title: openSourcePage.title, body: openSourcePage.body };
    case "developers": {
      const base = publicApiBaseUrl();
      return {
        base,
        groups: JSON.stringify(
          endpointsByTag().map(({ name, description, endpoints }) => ({
            name,
            description,
            endpoints: endpoints.map((endpoint) => ({
              method: endpoint.method,
              path: endpoint.path,
              summary: endpoint.summary,
              details: describeEndpoint(endpoint, base),
            })),
          })),
        ),
      };
    }
    case "licenses": {
      const { LICENSES } = await import("@/generated/licenses.gen");
      // The app has its own list of its own libraries.
      return { packages: JSON.stringify(LICENSES.website) };
    }
  }
}
