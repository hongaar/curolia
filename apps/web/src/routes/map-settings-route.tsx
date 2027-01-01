import { useMapMemberRole } from "@/hooks/use-map-access";
import { useMapSlugRouteSync } from "@/hooks/use-map-slug-route-sync";
import { useNativeScreen } from "@/hooks/use-native-screen";
import {
  mapSettingsHref,
  mapViewHref,
  publicMapLinkHref,
  resolveMapFromSettingsParam,
} from "@/lib/app-paths";
import { featureFlags } from "@/lib/feature-flags";
import { mapRouteForMap } from "@/lib/map-route";
import { hasNativeScreens } from "@/lib/native-screen";
import { siteOrigin } from "@/lib/site-origin";
import { useEnabledPlugins } from "@/lib/use-enabled-plugins";
import { MapSettingsPage } from "@/pages/map-settings-page";
import { useAuth } from "@/providers/auth-provider";
import { useMap } from "@/providers/map-context";
import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { useNavigate, useParams, useSearchParams } from "react-router-dom";

/** Added to the address to get the web's page, which also has the plugins with more than switches. */
export const FULL_MAP_SETTINGS = "form=full";

/**
 * A map's settings: the Android app's own screen behind the flag `nativeMapSettings`, else the
 * web page. The web app works out which map the address means and whether the person owns it.
 * The screen saves by itself and then says so: after `mapChanged` a renamed map is followed to
 * its new address, after `mapDeleted` another map opens, and after `pinsImported` its pins are
 * read again.
 */
export function MapSettingsRoute() {
  const { profileSlug, mapSlug } = useParams<{
    profileSlug: string;
    mapSlug: string;
  }>();
  const [search] = useSearchParams();
  const { user } = useAuth();
  const { maps, memberMaps, setActiveMapId } = useMap();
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
  const { plugins, userPluginsQuery } = useEnabledPlugins({
    queryEnabled: native && isOwner,
  });
  const settingsPath = route ? mapSettingsHref(route) : null;

  useEffect(() => {
    if (!native || !settingsPath || atAddress) return;
    navigate(settingsPath, { replace: true });
  }, [native, settingsPath, atAddress, navigate]);

  useNativeScreen("mapSettings", {
    enabled: native,
    params:
      map && route && settingsPath
        ? {
            id: map.id,
            owner: isOwner ? "1" : "0",
            link: `${siteOrigin()}${publicMapLinkHref(route)}`,
            full: `${settingsPath}?${FULL_MAP_SETTINGS}`,
            ...(userPluginsQuery.data && {
              plugins: JSON.stringify(
                plugins
                  .filter((plugin) => plugin.MapSettingsPanel)
                  .map((plugin) => ({
                    id: plugin.id,
                    title:
                      plugin.contributions?.mapSettings?.title ??
                      plugin.displayName,
                    description: plugin.description ?? "Plugin map settings.",
                  })),
              ),
            }),
          }
        : null,
    onAsk: async (what) => {
      if (!user || !map) throw new Error("Signed out");
      if (what === "mapDeleted") {
        // Away from here first: this map's settings are gone once the maps are read again.
        const next = maps.find((m) => m.id !== map.id);
        if (next) setActiveMapId(next.id);
        navigate(
          next?.owner_profile_slug
            ? mapViewHref("map", mapRouteForMap(next))
            : "/",
          { replace: true },
        );
      } else if (what === "mapChanged") {
        // The person may have given the map to someone else or turned a plugin's switch.
        for (const key of [
          "map_member_role",
          "map_plugins",
          "map_scoped_plugin_enabled",
        ]) {
          void queryClient.invalidateQueries({ queryKey: [key, map.id] });
        }
      } else if (what === "pinsImported") {
        for (const key of ["pins", "tags"]) {
          await queryClient.invalidateQueries({ queryKey: [key, map.id] });
        }
        return;
      } else {
        throw new Error(`Cannot do "${what}"`);
      }
      void queryClient.invalidateQueries({ queryKey: ["public_map"] });
      await queryClient.invalidateQueries({ queryKey: ["maps", user.id] });
    },
  });

  if (native || (wanted && route && isLoading)) return null;
  return <MapSettingsPage />;
}
