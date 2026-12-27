import { PinDetailBody, type PinRow } from "@/components/pins/pin-detail-body";
import { PinDetailInsetMapView } from "@/components/pins/pin-detail-inset-map";
import { PinFormDialogTrigger } from "@/components/pins/pin-form-dialog-trigger";
import { hasPinPluginDetailActions } from "@/components/pins/pin-plugin-detail-action-helpers";
import { PinPluginDetailActions } from "@/components/pins/pin-plugin-detail-actions";
import { useMapMemberRole } from "@/hooks/use-map-access";
import { useMapSlugRouteSync } from "@/hooks/use-map-slug-route-sync";
import { useMaxSm } from "@/hooks/use-max-sm";
import { useMinMd } from "@/hooks/use-min-md";
import { usePageTitle } from "@/hooks/use-page-title";
import { usePinDetailBack } from "@/hooks/use-pin-detail-back";
import { usePublicMapCrawlerBlockMeta } from "@/hooks/use-public-map-crawler-block-meta";
import { mapHrefWithSearch, mapViewHref, pinDetailHref } from "@/lib/app-paths";
import { mapRouteForMap } from "@/lib/map-route";
import {
  normalizeMapStyleOptions,
  normalizeMapStylePreset,
} from "@/lib/map-style";
import {
  applyMapCameraToSearchParams,
  applySelectedPinToSearchParams,
  normalizeCameraForUrl,
  PIN_FOCUS_ZOOM,
} from "@/lib/map-view-params";
import { formatPageTitle, pinPageTitle } from "@/lib/page-title";
import type { PinWithTags } from "@/lib/pin-with-tags";
import { resolvePinByMapSlug } from "@/lib/resolve-pin-slug";
import { supabase } from "@/lib/supabase";
import { useEnabledPlugins } from "@/lib/use-enabled-plugins";
import { usePinPhotosSignedUrls } from "@/lib/use-pin-photos";
import { useMap } from "@/providers/map-context";
import { Button } from "@curolia/ui/button";
import { CuroliaLoadingSplash } from "@curolia/ui/loading-splash";
import { AppPageLayout, PageCenteredError, PagePanel } from "@curolia/ui/page";
import { PageBackButton } from "@curolia/ui/page-back-button";
import { useQuery } from "@tanstack/react-query";
import { useEffect, useMemo } from "react";
import { useNavigate, useParams } from "react-router-dom";

function PinDetailPageNav({
  profileSlug,
  mapSlug,
  fallbackMapHref,
}: {
  profileSlug: string | undefined;
  mapSlug: string | undefined;
  fallbackMapHref: string | null;
}) {
  const { label, onBack } = usePinDetailBack({
    profileSlug,
    mapSlug,
    fallbackMapHref,
  });

  return <PageBackButton label={label} onClick={onBack} />;
}

export function PinDetailPage() {
  const { profileSlug, mapSlug, pinSlug } = useParams<{
    profileSlug: string;
    mapSlug: string;
    pinSlug: string;
  }>();
  const navigate = useNavigate();
  const isWideEnough = useMinMd();
  const isMaxSm = useMaxSm();
  const { plugins: enabledPlugins } = useEnabledPlugins();
  const {
    maps,
    activeMap,
    activeMapId,
    loading: mapsLoading,
    publicView,
  } = useMap();
  useMapSlugRouteSync(profileSlug, mapSlug);
  usePublicMapCrawlerBlockMeta(activeMap, publicView);

  const mapForRoute = useMemo(() => {
    if (!profileSlug?.trim() || !mapSlug?.trim()) return null;
    const profileNeedle = profileSlug.trim().toLowerCase();
    const mapNeedle = mapSlug.trim().toLowerCase();
    return (
      maps.find(
        (j) =>
          j.owner_profile_slug.trim().toLowerCase() === profileNeedle &&
          j.slug.trim().toLowerCase() === mapNeedle,
      ) ?? null
    );
  }, [maps, profileSlug, mapSlug]);

  const { canEdit } = useMapMemberRole(mapForRoute?.id);

  const pinQuery = useQuery({
    queryKey: ["pin", mapForRoute?.id, pinSlug],
    queryFn: async () => {
      if (!mapForRoute || !pinSlug?.trim()) return null;
      const resolved = await resolvePinByMapSlug(mapForRoute.id, pinSlug);
      if (!resolved) return null;
      const { data, error } = await supabase
        .from("pins")
        .select(
          `*,
          pin_tags ( tag_id, tags ( id, name, color, icon_emoji ) ),
          creator:profiles!pins_created_by_user_id_fkey ( display_name ),
          modifier:profiles!pins_modified_by_user_id_fkey ( display_name )`,
        )
        .eq("id", resolved.pinId)
        .maybeSingle();
      if (error) throw error;
      const row = data as PinRow | null;
      if (!row) return null;
      return {
        row,
        redirectSlug: resolved.redirected ? resolved.canonicalSlug : null,
      };
    },
    enabled: Boolean(mapForRoute && pinSlug?.trim()),
  });

  const pin = pinQuery.data?.row ?? null;
  const redirectSlug = pinQuery.data?.redirectSlug ?? null;
  const { photos, signedUrlByPhotoId } = usePinPhotosSignedUrls(pin?.id);
  const insetMarkerPhotoUrl = useMemo(() => {
    const first = [...photos]
      .sort((a, b) => a.sort_order - b.sort_order)
      .find((p) => p.storage_path);
    return first ? (signedUrlByPhotoId[first.id] ?? null) : null;
  }, [photos, signedUrlByPhotoId]);

  const mapPinsQuery = useQuery({
    queryKey: ["pins-sequence", mapForRoute?.id],
    queryFn: async () => {
      if (!mapForRoute) return [];
      const { data, error } = await supabase
        .from("pins")
        .select(
          `id, slug, title, date, end_date, lat, lng,
          pin_tags ( tag_id, tags ( id, name, color, icon_emoji ) )`,
        )
        .eq("map_id", mapForRoute.id);
      if (error) throw error;
      return (data ?? []) as PinWithTags[];
    },
    enabled: Boolean(mapForRoute),
  });
  const mapPins = mapPinsQuery.data ?? [];

  const mapRoute = useMemo(
    () => (mapForRoute ? mapRouteForMap(mapForRoute) : null),
    [mapForRoute],
  );

  useEffect(() => {
    if (!redirectSlug || !mapRoute) return;
    const path = pinDetailHref(mapRoute, redirectSlug);
    navigate(path, { replace: true });
  }, [redirectSlug, mapRoute, navigate]);

  const wrongMap = pin && mapForRoute && pin.map_id !== mapForRoute.id;
  const insetMapStyleOptions = useMemo(
    () => normalizeMapStyleOptions(mapForRoute),
    [mapForRoute],
  );

  const waitingForMap =
    Boolean(profileSlug?.trim() && mapSlug?.trim()) &&
    !mapForRoute &&
    mapsLoading;
  const waitingForPin =
    Boolean(mapForRoute) && (pinQuery.isPending || pinQuery.isFetching);

  const pageTitle =
    pin && mapForRoute && !wrongMap
      ? formatPageTitle(pinPageTitle(pin.title), mapForRoute.name)
      : waitingForMap || waitingForPin
        ? null
        : formatPageTitle("Pin not found");
  usePageTitle(pageTitle);

  if (waitingForMap || waitingForPin) {
    return <CuroliaLoadingSplash fill statusLabel="Loading" />;
  }

  if (!pin || wrongMap) {
    return (
      <PageCenteredError
        actions={
          <Button
            type="button"
            variant="outline"
            onClick={() => {
              const fromPin = pin
                ? maps.find((x) => x.id === pin.map_id)
                : null;
              const fallback =
                fromPin ?? maps.find((x) => x.id === activeMapId) ?? null;
              navigate(
                fallback?.owner_profile_slug && fallback.slug
                  ? mapViewHref("map", mapRouteForMap(fallback))
                  : "/",
              );
            }}
          >
            Home
          </Button>
        }
      >
        Pin not found or not in this map.
      </PageCenteredError>
    );
  }

  const mapHref = mapRoute
    ? mapHrefWithSearch(
        mapRoute,
        (() => {
          const baseParams = isWideEnough
            ? applySelectedPinToSearchParams(new URLSearchParams(), pin.slug)
            : new URLSearchParams();
          const params = applyMapCameraToSearchParams(
            baseParams,
            normalizeCameraForUrl({
              lat: pin.lat,
              lng: pin.lng,
              zoom: PIN_FOCUS_ZOOM,
            }),
          );
          return `?${params.toString()}`;
        })(),
      )
    : null;

  const insetMarkerTag =
    (pin.pin_tags ?? []).map((tt) => tt.tags).filter(Boolean)[0] ?? null;

  return (
    <AppPageLayout
      width="2xl"
      toolbar={
        <PinDetailPageNav
          profileSlug={profileSlug}
          mapSlug={mapSlug}
          fallbackMapHref={mapHref}
        />
      }
      toolbarEnd={
        isMaxSm && (canEdit || hasPinPluginDetailActions(enabledPlugins)) ? (
          <>
            <PinPluginDetailActions pin={pin} surface="header" />
            {canEdit ? (
              <PinFormDialogTrigger
                mapId={pin.map_id}
                pin={pin}
                variant="outline"
                size="sm"
              />
            ) : null}
          </>
        ) : null
      }
    >
      <PagePanel>
        <PinDetailBody
          pin={pin}
          photos={photos}
          signedUrlByPhotoId={signedUrlByPhotoId}
          permalinkMapRoute={mapRoute ?? undefined}
          mapPins={mapPins}
          topContent={
            isWideEnough && mapHref ? (
              <PinDetailInsetMapView
                lng={pin.lng}
                lat={pin.lat}
                markerEmoji={insetMarkerTag?.icon_emoji?.trim() || null}
                markerColor={insetMarkerTag?.color ?? null}
                markerPhotoUrl={insetMarkerPhotoUrl}
                mapHref={mapHref}
                mapAriaLabel="Open this pin on the map"
                mapStyle={normalizeMapStylePreset(mapForRoute?.style)}
                mapStyleOptions={insetMapStyleOptions}
              />
            ) : null
          }
        />
      </PagePanel>
    </AppPageLayout>
  );
}
