import { PinFormDialogTrigger } from "@/components/pins/pin-form-dialog-trigger";
import { PinLinkedPlaceSection } from "@/components/pins/pin-linked-place-section";
import { PinLinksList } from "@/components/pins/pin-links-list";
import { PinMetadataFooter } from "@/components/pins/pin-metadata-footer";
import { PinPlaceMetadataList } from "@/components/pins/pin-place-metadata-list";
import { countPinPluginDetailActions } from "@/components/pins/pin-plugin-detail-action-helpers";
import { PinPluginDetailActions } from "@/components/pins/pin-plugin-detail-actions";
import { useMapMemberRole } from "@/hooks/use-map-access";
import { useMaxSm } from "@/hooks/use-max-sm";
import { useMinMd } from "@/hooks/use-min-md";
import { pinDetailHref } from "@/lib/app-paths";
import { featureFlags } from "@/lib/feature-flags";
import type { MapRoute } from "@/lib/map-route";
import { reportablePerson } from "@/lib/moderation";
import { pinCoverPhoto } from "@/lib/pin-cover";
import { formatPinDateRange } from "@/lib/pin-dates";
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
import { useModeration } from "@/providers/moderation-provider";
import type { Photo, Pin } from "@/types/database";
import {
  OPEN_METEO_PLUGIN_ID,
  useOpenMeteoPinSubtitle,
} from "@curolia/plugin-open-meteo";
import { POI_PLUGIN_ID } from "@curolia/plugin-poi";
import { pinLocationLabel } from "@curolia/services/geocoding";
import { contrastingForeground } from "@curolia/ui";
import { Button } from "@curolia/ui/button";
import { PinMetadataFooterAction } from "@curolia/ui/pin-metadata-footer";
import {
  PinDetailContent,
  PinDetailDescription,
  PinDetailHeader,
  PinDetailHeaderMain,
  PinDetailTitle,
} from "@curolia/ui/pin-detail";
import { PinMetadataSubtitleContent } from "@curolia/ui/pin-metadata-subtitle";
import { PinPhotoGallery } from "@curolia/ui/pin-photo-gallery";
import { PinPhotoLightbox } from "@curolia/ui/pin-photo-lightbox";
import { TagBadge } from "@curolia/ui/tag-badge";
import { Link2Icon, MapPinIcon } from "lucide-react";
import { Suspense, use, useMemo, useState, type ReactNode } from "react";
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
  /** Extra buttons beside Edit: on the cover, or above the title without one. */
  extraActions?: ReactNode;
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

let partsPromise: Promise<typeof import("./pin-detail-parts")> | undefined;

/** Loaded once, when the first pin is opened. */
function loadPinDetailParts() {
  partsPromise ??= import("./pin-detail-parts");
  return partsPromise;
}

export function PinDetailBody(props: PinDetailBodyProps) {
  return (
    <Suspense fallback={null}>
      <PinDetailBodyContent {...props} />
    </Suspense>
  );
}

function PinDetailBodyContent({
  pin,
  photos,
  signedUrlByPhotoId,
  extraActions,
  topContent,
  permalinkMapRoute,
  mapPins,
  onNavigateSequencePin,
  sideSheet = false,
  bottomSheet = false,
}: PinDetailBodyProps) {
  const {
    OpenMeteoPinWeatherBadge,
    OpenMeteoPinWeatherBadgePlaceholder,
    PinDetailBadge,
    PinDetailBadgeRow,
    PinDetailCover,
    PinDetailMeta,
    PinDetailText,
    PinSequenceCompactNavSection,
    PinTripTimelineSection,
  } = use(loadPinDetailParts());
  const { user } = useAuth();
  const { openReport } = useModeration();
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

  /*
   * The cover runs across the top and is not shown a second time in the grid.
   * The map's pins already say whether a pin has photos, so the cover's place
   * is held before this pin's own photos have loaded.
   */
  const cover = useMemo(() => pinCoverPhoto(photos), [photos]);
  const coverUrl = cover ? (signedUrlByPhotoId[cover.id] ?? null) : null;
  const expectsCover =
    cover !== null ||
    (photos.length === 0 &&
      (mapPins?.find((p) => p.id === pin.id)?.photos?.length ?? 0) > 0);
  const surface = bottomSheet
    ? "bottomSheet"
    : sideSheet
      ? "sideSheet"
      : "page";

  const gridPhotos = useMemo(
    () => photos.filter((p) => p.id !== cover?.id),
    [photos, cover],
  );
  const galleryItems = useMemo(
    () => photosToGalleryItems(gridPhotos, signedUrlByPhotoId),
    [gridPhotos, signedUrlByPhotoId],
  );

  const photoPlaceholders = pinPhotoGalleryPlaceholderCount(
    gridPhotos,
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

  const showToolbarActions = !isMaxSm || bottomSheet;
  const showPluginActions =
    showToolbarActions && countPinPluginDetailActions(enabledPlugins) > 0;
  const showEditInToolbar = canEdit && showToolbarActions;
  const hasPermalink = Boolean(permalinkMapRoute && isWideEnough && sideSheet);
  const hasActions =
    showPluginActions ||
    showEditInToolbar ||
    hasPermalink ||
    Boolean(extraActions);

  const actions = (
    <>
      {showPluginActions ? (
        <PinPluginDetailActions pin={pin} surface="header" />
      ) : null}
      {showEditInToolbar ? (
        <PinFormDialogTrigger
          mapId={pin.map_id}
          pin={pin}
          variant="ghost"
          size="sm"
        />
      ) : null}
      {hasPermalink ? (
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
    </>
  );

  const dateLabel = formatPinDateRange(pin.date, pin.end_date) || null;
  const locationLabel = pinLocationLabel(pin)?.trim() || null;
  const weatherBadge = weatherSubtitle ? (
    <OpenMeteoPinWeatherBadge subtitle={weatherSubtitle} />
  ) : weatherSubtitlePending ? (
    <OpenMeteoPinWeatherBadgePlaceholder />
  ) : null;
  const showTripSequence = Boolean(mapPins);
  const showPhotoGrid = bottomSheet
    ? featureFlags.bottomSheetPhotoGrid
    : !sideSheet || featureFlags.sideSheetPhotoGrid;
  const hasText = Boolean(dateLabel || metadataSubtitle || pin.description);

  return (
    <>
      {/* One element with or without a photo, so the form the Edit button
          opened stays open when the pin gets its first photo. */}
      {expectsCover || hasActions ? (
        <PinDetailCover
          photo={expectsCover}
          src={coverUrl}
          alt={pin.title?.trim() || "Untitled place"}
          surface={surface}
          photoCount={photos.length}
          onOpen={
            cover ? () => setPhotoLightbox({ photoId: cover.id }) : undefined
          }
          actions={hasActions ? actions : null}
        />
      ) : null}
      <PinDetailHeader>
        <PinDetailHeaderMain>
          <PinDetailTitle>{pin.title || "Untitled place"}</PinDetailTitle>
          {showTripSequence ? (
            <PinSequenceCompactNavSection
              pinId={pin.id}
              mapPins={mapPins!}
              mapRoute={permalinkMapRoute ?? null}
              onNavigatePin={onNavigateSequencePin}
            />
          ) : null}
        </PinDetailHeaderMain>
        {showTripSequence ? (
          <PinTripTimelineSection
            pinId={pin.id}
            mapPins={mapPins!}
            mapRoute={permalinkMapRoute ?? null}
            onNavigatePin={onNavigateSequencePin}
          />
        ) : null}
        {locationLabel || weatherBadge ? (
          <PinDetailBadgeRow>
            {locationLabel ? (
              <PinDetailBadge icon={<MapPinIcon aria-hidden />}>
                {locationLabel}
              </PinDetailBadge>
            ) : null}
            {weatherBadge}
          </PinDetailBadgeRow>
        ) : null}
      </PinDetailHeader>
      <PinDetailContent>
        {topContent}
        {hasText ? (
          <PinDetailText>
            {dateLabel ? <PinDetailMeta>{dateLabel}</PinDetailMeta> : null}
            {metadataSubtitle ? (
              <PinDetailMeta>
                <PinMetadataSubtitleContent subtitle={metadataSubtitle} />
              </PinDetailMeta>
            ) : null}
            {pin.description ? (
              <PinDetailDescription
                markdown={pin.description}
                collapsible={sideSheet}
              />
            ) : null}
          </PinDetailText>
        ) : null}
        {tagBadges.length > 0 ? (
          <PinDetailBadgeRow>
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
          </PinDetailBadgeRow>
        ) : null}
        {gridPhotos.length > 0 ? (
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
              onReportComment={(comment) =>
                openReport({
                  type: "comment",
                  id: comment.id,
                  person: reportablePerson(
                    comment.authorUserId,
                    comment.authorName,
                    user?.id,
                  ),
                })
              }
            />
          );
        })}
        <PinMetadataFooter
          createdAt={pin.created_at}
          updatedAt={pin.updated_at}
          creatorDisplayName={pin.creator?.display_name}
          modifierDisplayName={pin.modifier?.display_name}
          action={
            canEdit ? null : (
              <PinMetadataFooterAction
                onClick={() =>
                  openReport({
                    type: "pin",
                    id: pin.id,
                    person: reportablePerson(
                      pin.created_by_user_id,
                      pin.creator?.display_name,
                      user?.id,
                    ),
                  })
                }
              >
                Report pin
              </PinMetadataFooterAction>
            )
          }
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
