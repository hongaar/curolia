import { mapSwitchHref, type MapWithOwnerSlug } from "@/lib/app-paths";
import type { PublicMapOwnerProfile } from "@/lib/fetch-public-map";
import { gravatarUrlFromHash } from "@/lib/gravatar";
import { defaultMapIcon } from "@/lib/map-display-icon";
import {
  MAP_VIEW_SEGMENTS,
  normalizeMapViewSettings,
} from "@/lib/map-view-settings";
import { publicProfileHref } from "@/lib/profile-route";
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

/** Who made the map, for the card on the native blog and gallery; null on one's own map. */
export function nativeMapOwner(
  owner: PublicMapOwnerProfile | null | undefined,
): string | null {
  if (!owner) return null;
  return JSON.stringify({
    name: owner.displayName,
    bio: owner.bio,
    avatar:
      owner.avatarUrl ??
      (owner.gravatarHash ? gravatarUrlFromHash(owner.gravatarHash) : null),
    path: publicProfileHref(owner.profileSlug),
  });
}

/** The views a map has turned on, such as `map,gallery`, for the native view switch. */
export function nativeMapViews(
  map: Pick<CuroliaMap, "default_map_view" | "enabled_map_views">,
): string {
  const { enabled } = normalizeMapViewSettings(map);
  return MAP_VIEW_SEGMENTS.filter((view) => enabled[view]).join(",");
}
