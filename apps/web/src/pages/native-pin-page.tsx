import { useMapMemberRole } from "@/hooks/use-map-access";
import { useMapSlugRouteSync } from "@/hooks/use-map-slug-route-sync";
import { useNativeScreen } from "@/hooks/use-native-screen";
import { usePinDetailBack } from "@/hooks/use-pin-detail-back";
import { mapViewHref, pinDetailHref, pinEditHref } from "@/lib/app-paths";
import { mapRouteForMap } from "@/lib/map-route";
import { resolvePinByMapSlug } from "@/lib/resolve-pin-slug";
import { PinDetailPage } from "@/pages/pin-detail-page";
import { useMap } from "@/providers/map-context";
import { useQuery } from "@tanstack/react-query";
import { useEffect } from "react";
import { useNavigate, useParams } from "react-router-dom";

/**
 * A pin's page as the Android app draws it itself (feature flag `nativePin`). The web app
 * still works out which pin the address means and whether the person may change it, and tells
 * the app. An address that leads to no pin gets the web page, which says so.
 */
export function NativePinPage() {
  const { profileSlug, mapSlug, pinSlug } = useParams<{
    profileSlug: string;
    mapSlug: string;
    pinSlug: string;
  }>();
  const navigate = useNavigate();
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
  const { canEdit } = useMapMemberRole(map?.id);

  const resolved = useQuery({
    queryKey: ["pin-slug", map?.id, pinSlug],
    queryFn: () => resolvePinByMapSlug(map!.id, pinSlug!),
    enabled: Boolean(map && pinSlug?.trim()),
  });
  const pin = resolved.data ?? null;

  useEffect(() => {
    if (pin?.redirected && route) {
      navigate(pinDetailHref(route, pin.canonicalSlug), { replace: true });
    }
  }, [pin, route, navigate]);

  const { onBack } = usePinDetailBack({
    profileSlug,
    mapSlug,
    fallbackMapHref: route ? mapViewHref("map", route) : null,
  });
  const waiting = map ? resolved.isPending : loading;

  useNativeScreen("pin", {
    enabled: true,
    onBack,
    params:
      pin && route && !pin.redirected
        ? {
            id: pin.pinId,
            pins: pinDetailHref(route, ""),
            edit: canEdit ? pinEditHref(route, pin.canonicalSlug) : null,
          }
        : null,
  });

  if (!waiting && !pin) return <PinDetailPage />;
  return null;
}
