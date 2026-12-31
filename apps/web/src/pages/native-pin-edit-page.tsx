import { useMapMemberRole } from "@/hooks/use-map-access";
import { useMapSlugRouteSync } from "@/hooks/use-map-slug-route-sync";
import { useNativeScreen } from "@/hooks/use-native-screen";
import { pinEditHref } from "@/lib/app-paths";
import { mapRouteForMap } from "@/lib/map-route";
import { resolvePinByMapSlug } from "@/lib/resolve-pin-slug";
import { PinEditPage } from "@/pages/pin-edit-page";
import { useMap } from "@/providers/map-context";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useNavigate, useParams } from "react-router-dom";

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
  const navigate = useNavigate();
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

  useNativeScreen("pinEdit", {
    enabled: true,
    onBack: () => {
      // The screen saved straight to the database, so what the web app remembers is old.
      void queryClient.invalidateQueries();
      void navigate(-1);
    },
    params:
      native && pin && route
        ? {
            id: pin.pinId,
            full: `${pinEditHref(route, pin.canonicalSlug)}?${FULL_PIN_FORM}`,
          }
        : null,
  });

  if (!waiting && !native) return <PinEditPage />;
  return null;
}
