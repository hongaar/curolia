import { audiencePaths } from "@curolia/site/content";

import {
  matchSsrRoute,
  SSR_STATIC_PATHNAMES,
  type StaticSsrRouteId,
} from "@/ssr/routes";
import { escapeHtml } from "@/ssr/escape-html";
import { staticPageMeta } from "@/ssr/static-pages";

export type SsrSmokeRoute = {
  path: string;
  titleIncludes: string;
  bodyIncludes: string;
};

const SMOKE_BODY_BY_ID: Partial<
  Record<Exclude<StaticSsrRouteId, "campaign" | "story">, string>
> = {
  home: "map",
  openSource: "built in the open",
  licenses: "open source",
  contact: "touch",
  deleteAccount: "What is deleted",
  developers: "Curolia API",
};

function staticTitleNeedle(id: StaticSsrRouteId): string {
  const title = staticPageMeta(id).title.replace(/ — Curolia$/, "");
  // Titles may contain "&", which SSR escapes as "&amp;" in <title>.
  return title.replaceAll("&", "&amp;");
}

/** Production smoke paths for fixed static SSR routes (from {@link SSR_STATIC_PATHNAMES}). */
export function getStaticSsrSmokeRoutes(): SsrSmokeRoute[] {
  return SSR_STATIC_PATHNAMES.map((path) => {
    const match = matchSsrRoute(path);
    if (
      !match ||
      match.kind !== "static" ||
      match.id === "campaign" ||
      match.id === "story"
    ) {
      throw new Error(`expected static SSR path: ${path}`);
    }
    const titleIncludes = staticTitleNeedle(match.id);
    return {
      path,
      titleIncludes,
      bodyIncludes: SMOKE_BODY_BY_ID[match.id] ?? titleIncludes,
    };
  });
}

/** Every page for one kind of visitor, such as `/for/travel`. */
export function getAudienceSsrSmokeRoutes(): SsrSmokeRoute[] {
  return audiencePaths.map((path) => ({
    path,
    titleIncludes: escapeHtml(
      staticPageMeta("campaign", path.slice("/for/".length)).title,
    ),
    bodyIncludes: "map",
  }));
}

export function getSsrSmokeRoutes(): SsrSmokeRoute[] {
  return [...getStaticSsrSmokeRoutes(), ...getAudienceSsrSmokeRoutes()];
}
