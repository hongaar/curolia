import { useMapMemberRole } from "@/hooks/use-map-access";
import { useMapSlugRouteSync } from "@/hooks/use-map-slug-route-sync";
import { useNativeScreen } from "@/hooks/use-native-screen";
import { addPinLink } from "@/lib/add-pin-link";
import { mapViewHref, pinEditHref } from "@/lib/app-paths";
import { removeMapCover } from "@/lib/map-cover";
import { mapRouteForMap } from "@/lib/map-route";
import { relocatePinAtLocation } from "@/lib/relocate-pin-at-location";
import { resolvePinByMapSlug } from "@/lib/resolve-pin-slug";
import { PinEditPage } from "@/pages/pin-edit-page";
import { useMap } from "@/providers/map-context";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect } from "react";
import { useParams } from "react-router-dom";

/** Added to the edit address to get the web's form, which changes everything about a pin. */
export const FULL_PIN_FORM = "form=full";

/**
 * The screen that changes a pin as the Android app draws it itself (feature flag
 * `nativePinEdit`). The web app works out which pin the address means and whether the person
 * may change it. Anything else gets the web page, which says what is wrong.
 */
export function NativePinEditPage() {
  const { profileSlug, mapSlug, pinSlug } = useParams<{
    profileSlug: string;
    mapSlug: string;
    pinSlug: string;
  }>();
  const queryClient = useQueryClient();
  const { maps, loading } = useMap();
  useMapSlugRouteSync(profileSlug, mapSlug);

  const profileNeedle = profileSlug?.trim().toLowerCase();
  const mapNeedle = mapSlug?.trim().toLowerCase();
  const map =
    maps.find(
      (m) =>
        m.owner_profile_slug.trim().toLowerCase() === profileNeedle &&
        m.slug.trim().toLowerCase() === mapNeedle,
    ) ?? null;
  const route = map ? mapRouteForMap(map) : null;
  const { canEdit, isLoading: roleLoading } = useMapMemberRole(map?.id);

  const resolved = useQuery({
    queryKey: ["pin-slug", map?.id, pinSlug],
    queryFn: () => resolvePinByMapSlug(map!.id, pinSlug!),
    enabled: Boolean(map && pinSlug?.trim()),
  });
  const pin = resolved.data ?? null;
  const waiting = map ? resolved.isPending || roleLoading : loading;
  const native = Boolean(pin && route && canEdit && !pin.redirected);

  // The screen writes straight to the database, also when it leaves for the map after deleting
  // the pin, so what the web app remembers is old whenever this page closes.
  useEffect(() => () => void queryClient.invalidateQueries(), [queryClient]);

  useNativeScreen("pinEdit", {
    enabled: true,
    // Naming a place is the web app's work: the screen only knows where the pin should go.
    onAsk: async (what, data) => {
      if (!pin || !map) throw new Error(`Cannot do "${what}"`);
      if (what === "movePin") {
        const { lat, lng } = data as { lat: number; lng: number };
        await relocatePinAtLocation({ pinId: pin.pinId, lat, lng });
      } else if (what === "addLink") {
        // Reading the page behind a link for its title and picture is the web app's work too.
        const { url, order } = data as { url: string; order: number };
        await addPinLink({
          pinId: pin.pinId,
          mapId: map.id,
          rawUrl: url,
          sortOrder: order,
        });
      } else if (what === "removeMapCover") {
        // The map's cover was a copy of a photo the screen just removed.
        await removeMapCover(map.id);
      } else {
        throw new Error(`Cannot do "${what}"`);
      }
    },
    params:
      native && pin && route
        ? {
            id: pin.pinId,
            full: `${pinEditHref(route, pin.canonicalSlug)}?${FULL_PIN_FORM}`,
            map: mapViewHref("map", route),
            style: map?.style ?? null,
          }
        : null,
  });

  if (!waiting && !native) return <PinEditPage />;
  return null;
}
