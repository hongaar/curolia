import { withUrlHash } from "@/lib/map-panel-pin-hash";
import { parsePublicMapShortcutPathname, type MapRoute } from "@/lib/map-route";
import {
  MAP_VIEW_PARAM,
  stripMapCameraFromSearchParams,
} from "@/lib/map-view-params";
import { normalizeMapViewSettings } from "@/lib/map-view-settings";
import type { CuroliaMap } from "@/types/database";

/** Views a map's owner can turn on and off and pick as the default. */
export type MapViewSegment = "map" | "blog" | "gallery";

/** Every view with an address; `timeline` is an experiment (`featureFlags.timelineView`). */
export type MapViewPathSegment = MapViewSegment | "timeline";

export type MapWithOwnerSlug = CuroliaMap & { owner_profile_slug: string };

export function mapViewHref(view: MapViewPathSegment, route: MapRoute): string {
  return `/${route.profileSlug.trim()}/${route.mapSlug.trim()}/${view}`;
}

/** Shareable public map URL (`/:profileSlug/:mapSlug`); redirects to `/map`. */
export function publicMapLinkHref(route: MapRoute): string {
  return `/${route.profileSlug.trim()}/${route.mapSlug.trim()}`;
}

export function publicMapShortcutRedirectHref(
  route: MapRoute,
  map?: Pick<MapWithOwnerSlug, "default_map_view" | "enabled_map_views"> | null,
): string {
  const view = normalizeMapViewSettings(map ?? null).defaultView;
  return mapViewHref(view, route);
}

export function resolvePublicMapShortcutRedirect(
  pathname: string,
): string | null {
  const route = parsePublicMapShortcutPathname(pathname);
  if (!route) return null;
  return publicMapShortcutRedirectHref(route);
}

/** Map settings stack route: `/:profileSlug/:mapSlug/settings`. */
export function mapSettingsHref(route: MapRoute): string {
  return `/${route.profileSlug.trim()}/${route.mapSlug.trim()}/settings`;
}

/** Resolve a map from settings route params (slug, or legacy UUID). */
export function resolveMapFromSettingsParam(
  maps: Array<CuroliaMap & { owner_profile_slug?: string }>,
  profileSlug: string | undefined,
  mapSlug: string | undefined,
): (CuroliaMap & { owner_profile_slug?: string }) | null {
  if (!mapSlug?.trim()) return null;
  const mapNeedle = mapSlug.trim().toLowerCase();
  const profileNeedle = profileSlug?.trim().toLowerCase();

  const bySlugs = maps.find((m) => {
    if (m.slug.trim().toLowerCase() !== mapNeedle) return false;
    if (!profileNeedle) return true;
    return (m.owner_profile_slug ?? "").trim().toLowerCase() === profileNeedle;
  });
  if (bySlugs) return bySlugs;

  return maps.find((m) => m.id === mapSlug) ?? null;
}

/** Map uses fullscreen chrome (floating toolbar, no page chrome). */
export function isMapFullscreenPathname(pathname: string): boolean {
  return /^\/[^/]+\/[^/]+\/(map|blog|gallery|timeline)\/?$/.test(pathname);
}

export function mapViewSegmentFromPathname(
  pathname: string,
): MapViewPathSegment {
  if (/^\/[^/]+\/[^/]+\/timeline\/?$/.test(pathname)) return "timeline";
  if (pathname.includes("/blog")) return "blog";
  if (pathname.includes("/gallery")) return "gallery";
  return "map";
}

/** Switch between map, blog, and gallery for the same map, keeping tag filters. */
export function mapViewSwitchHref(
  view: MapViewPathSegment,
  route: MapRoute,
  currentSearch: string = "",
): string {
  let p = new URLSearchParams(
    currentSearch.startsWith("?") ? currentSearch.slice(1) : currentSearch,
  );
  p = stripMapCameraFromSearchParams(p);
  p.delete(MAP_VIEW_PARAM.pin);
  const q = p.toString();
  const base = mapViewHref(view, route);
  return q ? `${base}?${q}` : base;
}

export function mapSwitchHref(
  nextMap: MapWithOwnerSlug,
  currentSearch: string,
): string {
  const view = normalizeMapViewSettings(nextMap).defaultView;
  const route = {
    profileSlug: nextMap.owner_profile_slug,
    mapSlug: nextMap.slug,
  };
  let p = new URLSearchParams(
    currentSearch.startsWith("?") ? currentSearch.slice(1) : currentSearch,
  );
  p = stripMapCameraFromSearchParams(p);
  p.delete("filter");
  p.delete("tags");
  p.delete(MAP_VIEW_PARAM.pin);
  const q = p.toString();
  const base = mapViewHref(view, route);
  return q ? `${base}?${q}` : base;
}

/** Stable pin detail URL: `/:profileSlug/:mapSlug/pin/:pinSlug`. */
export function pinDetailHref(route: MapRoute, pinSlug: string): string {
  return `/${route.profileSlug.trim()}/${route.mapSlug.trim()}/pin/${pinSlug.trim()}`;
}

/** Pin editor stack route: `/:profileSlug/:mapSlug/pin/:pinSlug/edit`. */
export function pinEditHref(route: MapRoute, pinSlug: string): string {
  return `${pinDetailHref(route, pinSlug)}/edit`;
}

export function mapHrefWithSearch(
  route: MapRoute,
  searchParamsStr: string,
): string {
  return mapViewHrefWithSearch("map", route, searchParamsStr);
}

export function mapViewHrefWithSearch(
  view: MapViewPathSegment,
  route: MapRoute,
  searchParamsStr: string,
  hash: string = "",
): string {
  const p = new URLSearchParams(
    searchParamsStr.startsWith("?")
      ? searchParamsStr.slice(1)
      : searchParamsStr,
  );
  const q = p.toString();
  const base = mapViewHref(view, route);
  return withUrlHash(q ? `${base}?${q}` : base, hash);
}
