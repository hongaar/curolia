import { mapViewSegmentFromPathname } from "@/lib/app-paths";
import { mapViewPageTitle, registerPageTitle } from "@/lib/page-title";
import { useMap } from "@/providers/map-context";
import { useLayoutEffect } from "react";
import { useLocation, useParams } from "react-router-dom";

/** Sets the browser title while this screen is the current one. Pass null until the name is known. */
export function usePageTitle(title: string | null): void {
  const { pathname } = useLocation();

  useLayoutEffect(() => {
    if (!title) return;
    return registerPageTitle(pathname, title);
  }, [pathname, title]);
}

/** Title for the map, blog and gallery views, led by the open pin when there is one. */
export function useMapViewPageTitle(pinTitle?: string | null): void {
  const { pathname } = useLocation();
  const { profileSlug, mapSlug } = useParams();
  const { activeMap, routeMapStatus } = useMap();

  // `activeMap` lags the URL while switching maps; don't show the previous map's name.
  const isRouteMap =
    activeMap?.slug.trim().toLowerCase() === mapSlug?.trim().toLowerCase() &&
    activeMap?.owner_profile_slug.trim().toLowerCase() ===
      profileSlug?.trim().toLowerCase();

  let title: string | null = null;
  if (activeMap && isRouteMap) {
    title = mapViewPageTitle(
      mapViewSegmentFromPathname(pathname),
      activeMap.name,
      pinTitle,
    );
  } else if (routeMapStatus === "unavailable") {
    title = "Map unavailable — Curolia";
  }
  usePageTitle(title);
}
