import { mapSwitchHref, type MapWithOwnerSlug } from "@/lib/app-paths";
import { defaultMapIcon } from "@/lib/map-display-icon";
import {
  MAP_VIEW_SEGMENTS,
  normalizeMapViewSettings,
} from "@/lib/map-view-settings";
import type { CuroliaMap } from "@/types/database";

/** The maps the Android app's native screens offer to switch to, as text for `useNativeScreen`. */
export function nativeMapChoices(maps: MapWithOwnerSlug[]): string {
  return JSON.stringify(
    maps.map((map) => ({
      id: map.id,
      name: map.name,
      emoji: map.icon_emoji ?? defaultMapIcon(),
      path: mapSwitchHref(map, ""),
    })),
  );
}

/** The views a map has turned on, such as `map,gallery`, for the native view switch. */
export function nativeMapViews(
  map: Pick<CuroliaMap, "default_map_view" | "enabled_map_views">,
): string {
  const { enabled } = normalizeMapViewSettings(map);
  return MAP_VIEW_SEGMENTS.filter((view) => enabled[view]).join(",");
}
