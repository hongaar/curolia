import { mapViewSegmentFromPathname } from "@/lib/app-paths";
import { isMapChromeRoute } from "@/lib/map-chrome";
import { isDarkBasemap, normalizeMapStylePreset } from "@/lib/map-style";
import { useMap } from "@/providers/map-context";
import { useTheme } from "next-themes";
import { useLocation } from "react-router-dom";

/**
 * How bright the map is behind controls that lie straight on it, without a background of
 * their own. That comes from the map's style, not from the theme. Undefined outside the map
 * view, where such controls lie on the theme's background.
 */
export function useBasemapTone(): "light" | "dark" | undefined {
  const { pathname } = useLocation();
  const { resolvedTheme } = useTheme();
  const { activeMap } = useMap();
  if (
    !isMapChromeRoute(pathname) ||
    mapViewSegmentFromPathname(pathname) !== "map"
  ) {
    return undefined;
  }
  return isDarkBasemap(normalizeMapStylePreset(activeMap?.style), resolvedTheme)
    ? "dark"
    : "light";
}
