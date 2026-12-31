import { useMapSlugRouteSync } from "@/hooks/use-map-slug-route-sync";
import { useMapViewAccess } from "@/hooks/use-map-view-access";
import { useNativeScreen } from "@/hooks/use-native-screen";
import { mapRouteForMap } from "@/lib/map-route";
import { useMap } from "@/providers/map-context";
import { useParams } from "react-router-dom";

/**
 * The map as the Android app draws it itself (feature flag `nativeMap`). The web app still
 * works out which map the address means and whether it may be seen, and tells the app.
 */
export function NativeMapPage() {
  const { profileSlug, mapSlug } = useParams<{
    profileSlug: string;
    mapSlug: string;
  }>();
  useMapSlugRouteSync(profileSlug, mapSlug);
  useMapViewAccess();
  const { activeMap } = useMap();
  const route = activeMap ? mapRouteForMap(activeMap) : null;

  useNativeScreen("map", {
    enabled: true,
    params:
      activeMap && route
        ? {
            id: activeMap.id,
            name: activeMap.name,
            emoji: activeMap.icon_emoji,
            style: activeMap.style,
            path: `/${route.profileSlug}/${route.mapSlug}`,
          }
        : null,
  });

  return null;
}
