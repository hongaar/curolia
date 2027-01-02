import { useBasemapTone } from "@/hooks/use-basemap-tone";
import { useMaxSm } from "@/hooks/use-max-sm";
import { mapViewHref } from "@/lib/app-paths";
import { mapRouteForMap } from "@/lib/map-route";
import { resolveMemberMapHomeHref } from "@/lib/member-map-home";
import { getStoredActiveMapId, useAuth } from "@/providers/auth-provider";
import { useMap } from "@/providers/map-context";
import {
  MainToolbarBrand,
  MainToolbarBrandAnchor,
} from "@curolia/ui/main-toolbar";
import { useTheme } from "next-themes";
import { useMemo } from "react";
import { Link, useLocation } from "react-router-dom";

function normalizePathname(pathname: string): string {
  if (pathname.length > 1 && pathname.endsWith("/")) {
    return pathname.slice(0, -1);
  }
  return pathname;
}

export function MainToolbarBrandLink({
  onOpenToolbar,
}: {
  /** Set while the toolbar is collapsed to the logo: a click opens it instead of navigating. */
  onOpenToolbar?: () => void;
}) {
  const { pathname } = useLocation();
  const { user } = useAuth();
  const { resolvedTheme } = useTheme();
  const { activeMap, memberMaps } = useMap();
  const isMobile = useMaxSm();
  const basemapTone = useBasemapTone();
  // On a phone map the logo sits straight on the basemap, elsewhere on the theme.
  const onDarkSurface =
    ((isMobile ? basemapTone : undefined) ?? resolvedTheme) === "dark";

  const brandTo = useMemo(() => {
    if (!user) return "/";
    if (activeMap?.owner_profile_slug && activeMap.slug.trim()) {
      return mapViewHref("map", mapRouteForMap(activeMap));
    }
    return resolveMemberMapHomeHref(memberMaps, getStoredActiveMapId());
  }, [user, activeMap, memberMaps]);

  const isCurrentHome =
    user && normalizePathname(pathname) === normalizePathname(brandTo);

  return (
    <MainToolbarBrandAnchor>
      {(className) => (
        <Link
          to={brandTo}
          className={className}
          aria-label={onOpenToolbar ? "Show toolbar" : "Curolia"}
          onClick={(event) => {
            if (onOpenToolbar) {
              event.preventDefault();
              onOpenToolbar();
              return;
            }
            if (isCurrentHome) {
              event.preventDefault();
            }
          }}
        >
          <MainToolbarBrand
            logoSrc={onDarkSurface ? "/logo-dark.svg" : "/logo.svg"}
          />
        </Link>
      )}
    </MainToolbarBrandAnchor>
  );
}
