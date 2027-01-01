import { useMapMemberRole } from "@/hooks/use-map-access";
import { useMapSlugRouteSync } from "@/hooks/use-map-slug-route-sync";
import { useNativeScreen } from "@/hooks/use-native-screen";
import { mapSettingsHref, resolveMapFromSettingsParam } from "@/lib/app-paths";
import { featureFlags } from "@/lib/feature-flags";
import { mapRouteForMap } from "@/lib/map-route";
import { hasNativeScreens } from "@/lib/native-screen";
import { MapSettingsPage } from "@/pages/map-settings-page";
import { useAuth } from "@/providers/auth-provider";
import { useMap } from "@/providers/map-context";
import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { useNavigate, useParams, useSearchParams } from "react-router-dom";

/** Added to the address to get the web's page, which also has the cover, sharing and plugins. */
export const FULL_MAP_SETTINGS = "form=full";

/**
 * A map's settings: the Android app's own screen behind the flag `nativeMapSettings`, else the
 * web page. The web app works out which map the address means and whether the person owns it.
 * The screen saves by itself and then says so (`mapChanged`), after which a renamed map is
 * followed to its new address.
 */
export function MapSettingsRoute() {
  const { profileSlug, mapSlug } = useParams<{
    profileSlug: string;
    mapSlug: string;
  }>();
  const [search] = useSearchParams();
  const { user } = useAuth();
  const { maps, memberMaps } = useMap();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  useMapSlugRouteSync(profileSlug, mapSlug);

  const wanted =
    featureFlags.nativeMapSettings &&
    hasNativeScreens() &&
    search.get("form") !== "full";

  // A renamed map is no longer at this address, so it is remembered by its id until the
  // address has followed it.
  const atAddress = resolveMapFromSettingsParam(maps, profileSlug, mapSlug);
  const address = `${profileSlug}/${mapSlug}`;
  const [seen, setSeen] = useState<{ id: string; address: string } | null>(
    null,
  );
  if (atAddress && (seen?.id !== atAddress.id || seen.address !== address)) {
    setSeen({ id: atAddress.id, address });
  }
  const map =
    atAddress ??
    (seen?.address === address
      ? (maps.find((m) => m.id === seen.id) ?? null)
      : null);
  const member = Boolean(map && memberMaps.some((m) => m.id === map.id));
  const { isOwner, isLoading } = useMapMemberRole(
    wanted && member ? map?.id : null,
  );
  const route = map && member ? mapRouteForMap(map) : null;
  const native = Boolean(wanted && route && !isLoading);
  const settingsPath = route ? mapSettingsHref(route) : null;

  useEffect(() => {
    if (!native || !settingsPath || atAddress) return;
    navigate(settingsPath, { replace: true });
  }, [native, settingsPath, atAddress, navigate]);

  useNativeScreen("mapSettings", {
    enabled: native,
    params:
      map && settingsPath
        ? {
            id: map.id,
            owner: isOwner ? "1" : "0",
            full: `${settingsPath}?${FULL_MAP_SETTINGS}`,
          }
        : null,
    onAsk: async (what) => {
      if (what !== "mapChanged" || !user)
        throw new Error(`Cannot do "${what}"`);
      await queryClient.invalidateQueries({ queryKey: ["maps", user.id] });
    },
  });

  if (native || (wanted && route && isLoading)) return null;
  return <MapSettingsPage />;
}
