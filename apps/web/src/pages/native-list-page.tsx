import { useMapOwnerCard } from "@/hooks/use-map-owner-card";
import { useMapSlugRouteSync } from "@/hooks/use-map-slug-route-sync";
import { useMapViewAccess } from "@/hooks/use-map-view-access";
import { useNativeScreen } from "@/hooks/use-native-screen";
import { mapRouteForMap } from "@/lib/map-route";
import {
  nativeMapChoices,
  nativeMapOwner,
  nativeMapViews,
} from "@/lib/native-map-params";
import { useMap } from "@/providers/map-context";
import { useParams } from "react-router-dom";

/**
 * A map's blog or gallery as the Android app draws it itself (feature flag `nativeLists`). The
 * web app still works out which map the address means and whether it may be seen.
 */
export function NativeListPage({ view }: { view: "blog" | "gallery" }) {
  const { profileSlug, mapSlug } = useParams<{
    profileSlug: string;
    mapSlug: string;
  }>();
  useMapSlugRouteSync(profileSlug, mapSlug);
  useMapViewAccess();
  const { activeMap, memberMaps } = useMap();
  const owner = useMapOwnerCard();
  const route = activeMap ? mapRouteForMap(activeMap) : null;

  useNativeScreen(view, {
    enabled: true,
    params:
      activeMap && route
        ? {
            id: activeMap.id,
            name: activeMap.name,
            description: activeMap.description,
            path: `/${route.profileSlug}/${route.mapSlug}`,
            views: nativeMapViews(activeMap),
            maps: nativeMapChoices(memberMaps),
            owner: nativeMapOwner(owner.show ? owner.profile : null),
          }
        : null,
  });

  return null;
}
