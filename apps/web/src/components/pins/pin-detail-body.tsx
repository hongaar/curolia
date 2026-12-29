import { PinFormDialogTrigger } from "@/components/pins/pin-form-dialog-trigger";
import { PinLinkedPlaceSection } from "@/components/pins/pin-linked-place-section";
import { PinLinksList } from "@/components/pins/pin-links-list";
import { PinMetadataFooter } from "@/components/pins/pin-metadata-footer";
import { PinPlaceMetadataList } from "@/components/pins/pin-place-metadata-list";
import { countPinPluginDetailActions } from "@/components/pins/pin-plugin-detail-action-helpers";
import { PinPluginDetailActions } from "@/components/pins/pin-plugin-detail-actions";
import {
  PinSequenceCompactNavSection,
  PinTripTimelineSection,
} from "@/components/pins/pin-sequence-nav-section";
import { useMapMemberRole } from "@/hooks/use-map-access";
import { useMaxSm } from "@/hooks/use-max-sm";
import { useMinMd } from "@/hooks/use-min-md";
import { pinDetailHref } from "@/lib/app-paths";
import { featureFlags } from "@/lib/feature-flags";
import type { MapRoute } from "@/lib/map-route";
import { buildCompactPinSubtitleRows } from "@/lib/pin-detail-subtitle";
import {
  photosToGalleryItems,
  pinPhotoGalleryPlaceholderCount,
} from "@/lib/pin-photo-gallery-items";
import { photosToLightboxItems } from "@/lib/pin-photo-lightbox-items";
import type { PinWithTags } from "@/lib/pin-with-tags";
import { supabase } from "@/lib/supabase";
import { useEnabledPlugins } from "@/lib/use-enabled-plugins";
import { usePinInteractionPlugins } from "@/lib/use-pin-interaction-plugins";
import { usePinMetadataSubtitle } from "@/lib/use-pin-metadata-subtitle";
import {
  useMapPluginOutputVisible,
  usePinOutputPlugins,
} from "@/lib/use-pin-output-plugins";
import { useAuth } from "@/providers/auth-provider";
import type { Photo, Pin } from "@/types/database";
import {
  OPEN_METEO_PLUGIN_ID,
  OpenMeteoPinWeatherSubtitle,
  OpenMeteoPinWeatherSubtitlePlaceholder,
  useOpenMeteoPinSubtitle,
} from "@curolia/plugin-open-meteo";
import { POI_PLUGIN_ID } from "@curolia/plugin-poi";
import { pinLocationLabel } from "@curolia/services/geocoding";
import { contrastingForeground } from "@curolia/ui";
import { Button } from "@curolia/ui/button";
import {
  PinDetailActionRow,
  PinDetailActions,
  PinDetailContent,
  PinDetailDescription,
  PinDetailHeader,
  PinDetailHeaderMain,
  PinDetailSubtitleNavRow,
  PinDetailSubtitleStack,
  PinDetailTagRow,
  PinDetailTitle,
} from "@curolia/ui/pin-detail";
import { PinMetadataSubtitleContent } from "@curolia/ui/pin-metadata-subtitle";
import { PinPhotoGallery } from "@curolia/ui/pin-photo-gallery";
import { PinPhotoLightbox } from "@curolia/ui/pin-photo-lightbox";
import { TagBadge } from "@curolia/ui/tag-badge";
import { Link2Icon } from "lucide-react";
import { useMemo, useState, type ReactNode } from "react";
import { Link } from "react-router-dom";

export type PinRow = Pin & {
  pin_tags?: {
    tag_id: string;
    tags: {
      id: string;
      name: string;
      color: string;
      icon_emoji: string | null;
    } | null;
  }[];
  creator?: { display_name: string | null } | null;
  modifier?: { display_name: string | null } | null;
};

interface PinDetailBodyProps {
  pin: PinRow;
  photos: Photo[];
  signedUrlByPhotoId: Record<string, string>;
  /** Extra elements rendered inside PinDetailActions alongside the Edit button. */
  extraActions?: ReactNode;
  /** Between title/actions and subtitle. */
  headerBelowActions?: ReactNode;
  /** Content rendered at the top of the content section (e.g. inset map). */
  topContent?: ReactNode;
  /**
   * Map route for trip-sequence navigation links. In the map side sheet, also
   * renders a permalink icon that opens the standalone pin detail page.
   */
  permalinkMapRoute?: MapRoute;
  /** Map pins for chronological travel sequence navigation. */
  mapPins?: PinWithTags[];
  onNavigateSequencePin?: (pin: PinWithTags) => void;
  /** Map side sheet: move extra pin actions below the title when more than one. */
  sideSheet?: boolean;
  /** Map bottom sheet: show toolbar actions on narrow viewports. */
  bottomSheet?: boolean;
}

export function PinDetailBody({
  pin,
  photos,
  signedUrlByPhotoId,
  extraActions,
  headerBelowActions,
  topContent,
  permalinkMapRoute,
  mapPins,
  onNavigateSequencePin,
  sideSheet = false,
  bottomSheet = false,
}: PinDetailBodyProps) {
  const { user } = useAuth();
  const { plugins: enabledPlugins } = useEnabledPlugins();
  const { mapOutputPlugins, viewerOutputPlugins } = usePinOutputPlugins(
    pin.id,
    pin.map_id,
  );
  const { interactionPlugins } = usePinInteractionPlugins(pin.map_id);
  const openMeteoOutputVisible = useMapPluginOutputVisible(
    pin.map_id,
    OPEN_METEO_PLUGIN_ID,
  );
  const { canEdit } = useMapMemberRole(pin.map_id);
  const isWideEnough = useMinMd();
  const isMaxSm = useMaxSm();
  const [photoLightbox, setPhotoLightbox] = useState<{
    photoId: string;
  } | null>(null);

  const tagBadges = useMemo(() => {
    const rows = pin.pin_tags ?? [];
    return rows.map((tt) => tt.tags).filter(Boolean) as {
      id: string;
      name: string;
      color: string;
      icon_emoji: string | null;
    }[];
  }, [pin]);

  const lightboxItems = useMemo(
    () => photosToLightboxItems(photos, signedUrlByPhotoId),
    [photos, signedUrlByPhotoId],
  );

  const galleryItems = useMemo(
    () => photosToGalleryItems(photos, signedUrlByPhotoId),
    [photos, signedUrlByPhotoId],
  );

  const photoPlaceholders = pinPhotoGalleryPlaceholderCount(
    photos,
    galleryItems,
  );

  const openMeteoGloballyEnabled = enabledPlugins.some(
    (p) => p.id === OPEN_METEO_PLUGIN_ID,
  );
  const poiGloballyEnabled = enabledPlugins.some((p) => p.id === POI_PLUGIN_ID);
  const { subtitle: weatherSubtitle, isPending: weatherSubtitlePending } =
    useOpenMeteoPinSubtitle({
      supabase,
      pinId: pin.id,
      mapId: pin.map_id,
      lat: pin.lat,
      lng: pin.lng,
      pinDate: pin.date,
      pinEndDate: pin.end_date,
      queryEnabled: openMeteoOutputVisible,
      syncEnabled: openMeteoGloballyEnabled && canEdit,
    });
  const metadataSubtitle = usePinMetadataSubtitle({
    pinId: pin.id,
  });

  const pluginActionCount = countPinPluginDetailActions(enabledPlugins);
  const showToolbarActions = !isMaxSm || bottomSheet;
  const showPluginActions = showToolbarActions && pluginActionCount > 0;
  const showEditInToolbar = canEdit && showToolbarActions;
  const pinToolbarActionCount =
    (showPluginActions ? pluginActionCount : 0) + (showEditInToolbar ? 1 : 0);
  const overflowPinActions =
    sideSheet &&
    (bottomSheet ? pinToolbarActionCount > 0 : pinToolbarActionCount > 1);
  const showPinActionsInHeader =
    (showPluginActions || showEditInToolbar) && !overflowPinActions;
  const hasHeaderPermalink = Boolean(
    permalinkMapRoute && isWideEnough && sideSheet,
  );
  const hasChromeActions = hasHeaderPermalink || Boolean(extraActions);
  const hasHeaderActions =
    showPinActionsInHeader || hasChromeActions || overflowPinActions;

  const pinToolbarActions = (
    <>
      {showPluginActions ? (
        <PinPluginDetailActions pin={pin} surface="header" />
      ) : null}
      {showEditInToolbar ? (
        <PinFormDialogTrigger
          mapId={pin.map_id}
          pin={pin}
          variant="outline"
          size="sm"
        />
      ) : null}
    </>
  );

  const {
    dateRow: pinDateSubtitle,
    locationWeatherRow: pinLocationWeatherSubtitle,
    enrichmentRow: pinEnrichmentSubtitle,
  } = buildCompactPinSubtitleRows({
    date: pin.date,
    endDate: pin.end_date,
    locationLabel: pinLocationLabel(pin),
    weather: weatherSubtitle ? (
      <OpenMeteoPinWeatherSubtitle subtitle={weatherSubtitle} />
    ) : weatherSubtitlePending ? (
      <OpenMeteoPinWeatherSubtitlePlaceholder />
    ) : null,
    enrichment: metadataSubtitle ? (
      <PinMetadataSubtitleContent subtitle={metadataSubtitle} />
    ) : null,
  });
  const pinDateLocationRows = [
    pinDateSubtitle,
    pinLocationWeatherSubtitle,
    pinEnrichmentSubtitle,
  ].filter((row) => row != null && row !== "" && row !== false);
  const showTripSequence = Boolean(mapPins);
  const showPhotoGrid = bottomSheet
    ? featureFlags.bottomSheetPhotoGrid
    : !sideSheet || featureFlags.sideSheetPhotoGrid;

  return (
    <>
      <PinDetailHeader>
        <PinDetailHeaderMain>
          <PinDetailTitle>{pin.title || "Untitled place"}</PinDetailTitle>
          {hasHeaderActions ? (
            <PinDetailActions>
              {showPinActionsInHeader ? pinToolbarActions : null}
              {hasHeaderPermalink ? (
                <Button
                  variant="ghost"
                  size="icon-sm"
                  aria-label="Open full pin detail page"
                  render={
                    <Link
                      to={{
                        pathname: pinDetailHref(permalinkMapRoute!, pin.slug),
                        hash: "",
                      }}
                    />
                  }
                >
                  <Link2Icon />
                </Button>
              ) : null}
              {extraActions}
            </PinDetailActions>
          ) : null}
        </PinDetailHeaderMain>
        {overflowPinActions ? (
          <PinDetailActionRow>{pinToolbarActions}</PinDetailActionRow>
        ) : null}
        {headerBelowActions}
        {pinDateLocationRows.length > 0 || showTripSequence ? (
          <PinDetailSubtitleNavRow
            trailing={
              showTripSequence ? (
                <PinSequenceCompactNavSection
                  pinId={pin.id}
                  mapPins={mapPins!}
                  mapRoute={permalinkMapRoute ?? null}
                  onNavigatePin={onNavigateSequencePin}
                />
              ) : null
            }
          >
            {pinDateLocationRows.length > 0 ? (
              <PinDetailSubtitleStack rows={pinDateLocationRows} />
            ) : null}
          </PinDetailSubtitleNavRow>
        ) : null}
        {showTripSequence ? (
          <PinTripTimelineSection
            pinId={pin.id}
            mapPins={mapPins!}
            mapRoute={permalinkMapRoute ?? null}
            onNavigatePin={onNavigateSequencePin}
          />
        ) : null}
        {tagBadges.length > 0 ? (
          <PinDetailTagRow>
            {tagBadges.map((t) => (
              <TagBadge
                key={t.id}
                style={{
                  backgroundColor: t.color,
                  color: contrastingForeground(t.color),
                }}
              >
                {t.icon_emoji ? `${t.icon_emoji} ` : ""}
                {t.name}
              </TagBadge>
            ))}
          </PinDetailTagRow>
        ) : null}
      </PinDetailHeader>
      <PinDetailContent>
        {topContent}
        {pin.description ? (
          <PinDetailDescription
            markdown={pin.description}
            collapsible={sideSheet}
          />
        ) : null}
        {photos.length > 0 || photoPlaceholders > 0 ? (
          <PinPhotoGallery
            items={galleryItems}
            loadingPlaceholders={photoPlaceholders}
            layout={showPhotoGrid ? "rows" : "strip"}
            balanceArea
            stripBleed={!showPhotoGrid}
            stripThumbHeight={bottomSheet ? 150 : 200}
            onOpen={(photoId) => setPhotoLightbox({ photoId })}
          />
        ) : null}
        <PinPlaceMetadataList
          pinId={pin.id}
          mapId={pin.map_id}
          lat={pin.lat}
          lng={pin.lng}
          poiEnabled={poiGloballyEnabled}
        />
        <PinLinksList pinId={pin.id} />
        {canEdit
          ? enabledPlugins.map((p) => {
              const Slot = p.PinSuggestionSlot;
              if (!Slot) return null;
              return (
                <Slot
                  key={`suggestion-${p.id}`}
                  supabase={supabase}
                  userId={user?.id}
                  pinId={pin.id}
                  mapId={pin.map_id}
                  pinLat={pin.lat}
                  pinLng={pin.lng}
                  canEdit
                />
              );
            })
          : null}
        {pin.place_id ? <PinLinkedPlaceSection placeId={pin.place_id} /> : null}
        {mapOutputPlugins.map((p) => {
          const Section = p.PinDetailSection;
          if (!Section) return null;
          return (
            <Section
              key={`detail-map-${p.id}`}
              supabase={supabase}
              userId={user?.id}
              pinId={pin.id}
              mapId={pin.map_id}
              pinDate={pin.date}
              pinEndDate={pin.end_date}
              pinSurface="display"
            />
          );
        })}
        {viewerOutputPlugins.map((p) => {
          const Section = p.PinDetailSection;
          if (!Section) return null;
          return (
            <Section
              key={`detail-viewer-${p.id}`}
              supabase={supabase}
              userId={user?.id}
              pinId={pin.id}
              mapId={pin.map_id}
              pinDate={pin.date}
              pinEndDate={pin.end_date}
              pinSurface="display"
            />
          );
        })}
        {interactionPlugins.map((p) => {
          const Section = p.PinInteractionSection;
          if (!Section) return null;
          return (
            <Section
              key={`interaction-${p.id}`}
              supabase={supabase}
              userId={user?.id}
              pinId={pin.id}
              mapId={pin.map_id}
              pinDate={pin.date}
              pinEndDate={pin.end_date}
              pinSurface="display"
            />
          );
        })}
        <PinMetadataFooter
          createdAt={pin.created_at}
          updatedAt={pin.updated_at}
          creatorDisplayName={pin.creator?.display_name}
          modifierDisplayName={pin.modifier?.display_name}
        />
      </PinDetailContent>
      <PinPhotoLightbox
        open={photoLightbox !== null}
        onOpenChange={(o) => {
          if (!o) setPhotoLightbox(null);
        }}
        items={lightboxItems}
        initialPhotoId={photoLightbox?.photoId ?? null}
        title={pin.title?.trim() || "Untitled place"}
      />
    </>
  );
}
