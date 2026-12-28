import { mapViewHref, mapViewSegmentFromPathname } from "@/lib/app-paths";
import { isMapChromeRoute } from "@/lib/map-chrome";
import { useMaxSm } from "@/hooks/use-max-sm";
import { mapRouteForMap } from "@/lib/map-route";
import { normalizeMapStylePreset } from "@/lib/map-style";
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
  const isMobile = useMaxSm();
  const { activeMap, memberMaps } = useMap();
  const overlayNameTone = isMapChromeRoute(pathname)
    ? (() => {
        const preset = normalizeMapStylePreset(activeMap?.style);
        if (preset === "satellite") return "light" as const;
        if (preset === "street") return "dark" as const;
        return undefined;
      })()
    : undefined;

  // On a phone map the logo sits straight on the basemap, elsewhere on the theme.
  const basemapTone =
    isMobile && mapViewSegmentFromPathname(pathname) === "map"
      ? overlayNameTone
      : undefined;
  const onDarkSurface = basemapTone
    ? basemapTone === "light"
    : resolvedTheme === "dark";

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
            overlayNameTone={overlayNameTone}
            logoSrc={onDarkSurface ? "/logo-dark.svg" : "/logo.svg"}
          />
        </Link>
      )}
    </MainToolbarBrandAnchor>
  );
}
