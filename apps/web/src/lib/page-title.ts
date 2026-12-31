import { matchSsrRoute } from "@/ssr/routes";
import { DEFAULT_TITLE, matchSpaPageMeta, SITE_NAME } from "@/ssr/seo";
import { staticPageMeta } from "@/ssr/static-pages";

/** `Paris — Europe — Curolia`; blank parts are skipped. */
export function formatPageTitle(
  ...parts: Array<string | null | undefined>
): string {
  return [...parts.map((part) => part?.trim()), SITE_NAME]
    .filter(Boolean)
    .join(" — ");
}

/** Title for screens whose name depends only on the path; null when it needs data (maps, pins, profiles). */
export function staticPageTitle(pathname: string): string | null {
  const ssrRoute = matchSsrRoute(pathname);
  if (ssrRoute?.kind === "static") {
    return staticPageMeta(ssrRoute.id, ssrRoute.campaignId).title;
  }
  const title = matchSpaPageMeta(pathname)?.title ?? DEFAULT_TITLE;
  return title === DEFAULT_TITLE ? null : title;
}

/** Matches the server-rendered titles for blog and pin pages. */
export function mapViewPageTitle(
  view: "map" | "blog" | "gallery" | "timeline",
  mapName: string,
  pinTitle?: string | null,
): string {
  if (pinTitle) return formatPageTitle(pinTitle, mapName);
  const title = formatPageTitle(mapName);
  return view === "map" ? title : `${title} ${view}`;
}

export function pinPageTitle(title: string | null | undefined): string {
  return title?.trim() || "Untitled place";
}

const titlesByPathname = new Map<string, string>();
const listeners = new Set<() => void>();

/**
 * Screens register a title for their own path rather than writing `document.title`:
 * the map stays mounted under stacked screens, so several can be live at once.
 */
export function registerPageTitle(pathname: string, title: string): () => void {
  titlesByPathname.set(pathname, title);
  listeners.forEach((listener) => listener());
  return () => {
    if (titlesByPathname.get(pathname) !== title) return;
    titlesByPathname.delete(pathname);
    listeners.forEach((listener) => listener());
  };
}

export function getRegisteredPageTitle(pathname: string): string | null {
  return titlesByPathname.get(pathname) ?? null;
}

export function subscribePageTitles(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}
