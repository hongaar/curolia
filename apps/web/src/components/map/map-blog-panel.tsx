import { FloatingPanel } from "@/components/layout/floating-panel";
import { BlogPinListSortLead } from "@/components/map/blog-pin-list-sort-lead";
import { PinBlogMetaSummaries } from "@/components/map/pin-blog-meta-summaries";
import { PublicMapOwnerCard } from "@/components/map/public-map-owner-card";
import { useStableCallback } from "@/hooks/use-stable-callback";
import { useMapPins } from "@/hooks/use-map-pins";
import { useScrollPositionRestore } from "@/hooks/use-scroll-position-restore";
import { useBlogPinListSort } from "@/hooks/use-blog-pin-list-order";
import { useMapOwnerCard } from "@/hooks/use-map-owner-card";
import { orderedBlogPinList } from "@/lib/blog-pin-list-order";
import { formatPinDateRange } from "@/lib/pin-dates";
import {
  photosToGalleryItems,
  pinPhotoGalleryPlaceholderCount,
} from "@/lib/pin-photo-gallery-items";
import { photosToLightboxItems } from "@/lib/pin-photo-lightbox-items";
import { filterPinsByTags, type PinWithTags } from "@/lib/pin-with-tags";
import { supabase } from "@/lib/supabase";
import { useMapPinsPhotosSignedUrls } from "@/lib/use-pin-photos";
import { usePinMetaSummaryPlugins } from "@/lib/use-pin-meta-summary-plugins";
import { useMap } from "@/providers/map-context";
import type { Photo } from "@/types/database";
import type { PluginDefinition } from "@curolia/plugin-contract";
import { contrastingForeground } from "@curolia/ui";
import {
  BlogContent,
  BlogEmptyPanel,
  BlogHeader,
  BlogPinActions,
  BlogPinDate,
  BlogPinDescription,
  BlogPinGallery,
  BlogPinList,
  BlogPinTitle,
  BlogPinTitleButton,
  BlogPinTitleLink,
  BlogScroll,
  BlogScrollToolbarRow,
  BlogTagRow,
  BlogLead,
  BlogTitle,
} from "@curolia/ui/blog";
import { Button } from "@curolia/ui/button";
import {
  MapBlogSidePanelContent,
  MapBlogSidePanelGallery,
  MapBlogSidePanelPinBody,
  MapBlogSidePanelScroll,
} from "@curolia/ui/map";
import { PageMuted } from "@curolia/ui/page";
import { PinPhotoGallery } from "@curolia/ui/pin-photo-gallery";
import { PinPhotoLightbox } from "@curolia/ui/pin-photo-lightbox";
import { TagBadge } from "@curolia/ui/tag-badge";
import { useQuery } from "@tanstack/react-query";
import { PanelRight } from "lucide-react";
import {
  memo,
  useCallback,
  useMemo,
  useRef,
  useState,
  type ReactNode,
  type RefObject,
} from "react";
import { Link, useSearchParams } from "react-router-dom";

import type { MapPanelPinConnectorAnchor } from "@/components/map/map-panel-pin-connector";
import { pinDetailHref } from "@/lib/app-paths";
import type { MapRoute } from "@/lib/map-route";
import { mapRouteForMap } from "@/lib/map-route";
import { pinRouteColor } from "@/lib/pin-map-route-colors";
import { pinSequenceTagColor } from "@/lib/pin-sequence";
import { resolveFilterTagIdsFromSearchParams } from "@/lib/map-view-params";

const NO_PHOTOS: Photo[] = [];

type MapBlogPanelProps = {
  /** Non-embedded only: row at the top of the scroll (e.g. mobile map picker). */
  scrollToolbar?: ReactNode;
  mapSlug: string | undefined;
  /** Embedded in the map page side panel — pin links open the map pin sheet. */
  embedded?: boolean;
  onViewPin?: (pinId: string) => void;
  scrollRootRef?: RefObject<HTMLDivElement | null>;
  /** Desktop map+blog: hover a pin section to focus it on the map. */
  onPinHover?: (pinId: string, anchor: MapPanelPinConnectorAnchor) => void;
  onPinHoverEnd?: () => void;
  /** Pin selected on the map — title/card shows its tag-colored active state. */
  activePinId?: string | null;
};

export function MapBlogPanel({
  mapSlug,
  embedded = false,
  onViewPin,
  scrollRootRef,
  onPinHover,
  onPinHoverEnd,
  activePinId,
  scrollToolbar,
}: MapBlogPanelProps) {
  const ownScrollRef = useRef<HTMLDivElement>(null);
  const blogScrollRef = scrollRootRef ?? ownScrollRef;
  useScrollPositionRestore(blogScrollRef, "data-blog-pin-id", !embedded);
  const [searchParams] = useSearchParams();
  const { activeMapId, activeMap, loading: mapLoading } = useMap();
  const {
    order: blogListOrder,
    direction: blogListDirection,
    setOrder: setBlogListOrder,
    setDirection: setBlogListDirection,
  } = useBlogPinListSort(activeMapId);

  const blogMapRoute = useMemo(
    () => (activeMap ? mapRouteForMap(activeMap) : null),
    [activeMap],
  );
  const { metaSummaryPlugins } = usePinMetaSummaryPlugins(activeMapId ?? "");
  const handleViewPin = useStableCallback(onViewPin);
  const handlePinHover = useStableCallback(onPinHover);
  const handlePinHoverEnd = useStableCallback(onPinHoverEnd);
  const { profile: ownerProfile, show: showOwnerCard } = useMapOwnerCard();
  const [photoLightbox, setPhotoLightbox] = useState<{
    pinId: string;
    photoId: string;
  } | null>(null);

  const openPhoto = useCallback(
    (pinId: string, photoId: string) => setPhotoLightbox({ pinId, photoId }),
    [],
  );

  const pinsQuery = useMapPins(activeMapId, { enabled: !mapLoading });

  const tagsQuery = useQuery({
    queryKey: ["tags", activeMapId],
    queryFn: async () => {
      if (!activeMapId) return [];
      const { data, error } = await supabase
        .from("tags")
        .select("*")
        .eq("map_id", activeMapId);
      if (error) throw error;
      return data ?? [];
    },
    enabled: Boolean(activeMapId) && !mapLoading,
  });

  const tags = useMemo(() => tagsQuery.data ?? [], [tagsQuery.data]);
  const filterTagIds = useMemo(
    () => resolveFilterTagIdsFromSearchParams(searchParams, tags),
    [searchParams, tags],
  );

  const pins = useMemo(() => pinsQuery.data ?? [], [pinsQuery.data]);
  const visible = useMemo(
    () => filterPinsByTags(pins, filterTagIds),
    [pins, filterTagIds],
  );
  const orderedVisible = useMemo(
    () =>
      orderedBlogPinList(visible, {
        order: blogListOrder,
        direction: blogListDirection,
      }),
    [visible, blogListOrder, blogListDirection],
  );
  const visiblePinIds = useMemo(
    () => orderedVisible.map((t) => t.id),
    [orderedVisible],
  );
  const { photosByPinId, signedUrlByPhotoId } = useMapPinsPhotosSignedUrls(
    activeMapId ?? undefined,
    visiblePinIds,
  );

  const blogLightboxItems = useMemo(() => {
    if (!photoLightbox) return [];
    const ps = photosByPinId.get(photoLightbox.pinId) ?? [];
    return photosToLightboxItems(ps, signedUrlByPhotoId);
  }, [photoLightbox, photosByPinId, signedUrlByPhotoId]);

  const blogLightboxTitle = useMemo(() => {
    if (!photoLightbox) return undefined;
    const t = orderedVisible.find((x) => x.id === photoLightbox.pinId);
    return t?.title?.trim() || "Untitled pin";
  }, [photoLightbox, orderedVisible]);

  const blogHeader = (
    <BlogHeader>
      <BlogTitle>{activeMap?.name?.trim() || mapSlug || "Map"}</BlogTitle>
      {activeMap?.description?.trim() ? (
        <BlogLead>{activeMap.description.trim()}</BlogLead>
      ) : null}
      {showOwnerCard && ownerProfile ? (
        <PublicMapOwnerCard profile={ownerProfile} />
      ) : null}
      <BlogPinListSortLead
        order={blogListOrder}
        direction={blogListDirection}
        onOrderChange={setBlogListOrder}
        onDirectionChange={setBlogListDirection}
      />
    </BlogHeader>
  );

  const emptyPanel =
    visible.length === 0 ? (
      <FloatingPanel>
        <BlogEmptyPanel>
          <PageMuted>
            {pins.length === 0
              ? "No pins yet — add one from the toolbar."
              : "No pins match the current filters."}
          </PageMuted>
        </BlogEmptyPanel>
      </FloatingPanel>
    ) : null;

  const pinList =
    visible.length > 0 ? (
      <BlogPinList>
        {orderedVisible.map((t) => (
          <BlogPinEntry
            key={t.id}
            pin={t}
            blogMapRoute={blogMapRoute}
            metaSummaryPlugins={metaSummaryPlugins}
            photos={photosByPinId.get(t.id) ?? NO_PHOTOS}
            signedUrlByPhotoId={signedUrlByPhotoId}
            embedded={embedded}
            onViewPin={onViewPin ? handleViewPin : undefined}
            onPinHover={onPinHover ? handlePinHover : undefined}
            onPinHoverEnd={handlePinHoverEnd}
            active={t.id === activePinId}
            onOpenPhoto={openPhoto}
          />
        ))}
      </BlogPinList>
    ) : null;

  const scrollBody = (
    <BlogContent>
      {blogHeader}
      {emptyPanel}
      {pinList}
    </BlogContent>
  );

  return (
    <>
      {embedded ? (
        <MapBlogSidePanelScroll ref={scrollRootRef}>
          <MapBlogSidePanelContent>
            {blogHeader}
            {emptyPanel}
          </MapBlogSidePanelContent>
          {pinList}
        </MapBlogSidePanelScroll>
      ) : (
        <BlogScroll ref={blogScrollRef}>
          {scrollToolbar ? (
            <BlogScrollToolbarRow>{scrollToolbar}</BlogScrollToolbarRow>
          ) : null}
          {scrollBody}
        </BlogScroll>
      )}

      <PinPhotoLightbox
        open={photoLightbox !== null}
        onOpenChange={(o) => {
          if (!o) setPhotoLightbox(null);
        }}
        items={blogLightboxItems}
        initialPhotoId={photoLightbox?.photoId ?? null}
        title={blogLightboxTitle}
      />
    </>
  );
}

/** Memoized: the map page re-renders on every hover and pan, and lists can be long. */
const BlogPinEntry = memo(function BlogPinEntry({
  pin: t,
  blogMapRoute,
  metaSummaryPlugins,
  photos: pinPhotos,
  signedUrlByPhotoId,
  embedded,
  onViewPin,
  onPinHover,
  onPinHoverEnd,
  onOpenPhoto,
  active,
}: {
  pin: PinWithTags;
  blogMapRoute: MapRoute | null;
  metaSummaryPlugins: readonly PluginDefinition[];
  photos: Photo[];
  signedUrlByPhotoId: Record<string, string>;
  embedded: boolean;
  onViewPin?: (pinId: string) => void;
  onPinHover?: (pinId: string, anchor: MapPanelPinConnectorAnchor) => void;
  onPinHoverEnd?: () => void;
  onOpenPhoto: (pinId: string, photoId: string) => void;
  active: boolean;
}) {
  const openPhoto = useCallback(
    (photoId: string) => onOpenPhoto(t.id, photoId),
    [onOpenPhoto, t.id],
  );
  const titleAnchorRef = useRef<HTMLSpanElement>(null);
  const accentColor = pinRouteColor(pinSequenceTagColor(t));
  const pinEntryRef = useRef<HTMLLIElement>(null);
  const tagRows = (t.pin_tags ?? []).map((tt) => tt.tags).filter(Boolean) as {
    id: string;
    name: string;
    color: string;
    icon_emoji: string | null;
  }[];
  const galleryItems = photosToGalleryItems(pinPhotos, signedUrlByPhotoId);
  const photoPlaceholders = pinPhotoGalleryPlaceholderCount(
    pinPhotos,
    galleryItems,
  );
  const pinSlug = t.slug?.trim();
  const detailHref =
    blogMapRoute && pinSlug ? pinDetailHref(blogMapRoute, pinSlug) : "#";

  const titleBlock = (
    <>
      {t.date ? (
        <BlogPinDate dateTime={t.date}>
          {formatPinDateRange(t.date, t.end_date)}
        </BlogPinDate>
      ) : null}
      <BlogPinTitle spaced={Boolean(t.date)}>
        <span ref={titleAnchorRef} data-pin-line-anchor>
          {embedded && onViewPin ? (
            <BlogPinTitleButton
              onClick={() => onViewPin(t.id)}
              accentColor={accentColor}
              active={active}
            >
              {t.title?.trim() || "Untitled pin"}
            </BlogPinTitleButton>
          ) : (
            <BlogPinTitleLink
              to={detailHref}
              accentColor={accentColor}
              active={active}
            >
              {t.title?.trim() || "Untitled pin"}
            </BlogPinTitleLink>
          )}
        </span>
      </BlogPinTitle>
      {tagRows.length > 0 ? (
        <BlogTagRow>
          {tagRows.map((tag) => (
            <TagBadge
              key={tag.id}
              style={{
                backgroundColor: tag.color,
                color: contrastingForeground(tag.color),
              }}
            >
              {tag.icon_emoji ? <span>{tag.icon_emoji}</span> : null}
              {tag.name}
            </TagBadge>
          ))}
        </BlogTagRow>
      ) : null}
      {t.description?.trim() ? (
        <BlogPinDescription markdown={t.description.trim()} />
      ) : null}
    </>
  );

  const actionsBlock = (
    <>
      <PinBlogMetaSummaries
        mapId={t.map_id}
        pinId={t.id}
        plugins={metaSummaryPlugins}
      />
      <BlogPinActions>
        {embedded && onViewPin ? (
          <Button variant="secondary" onClick={() => onViewPin(t.id)}>
            Pin details
            <PanelRight aria-hidden />
          </Button>
        ) : (
          <Button
            variant="secondary"
            render={
              <Link
                to={detailHref}
                onClick={(e) => {
                  if (detailHref === "#") e.preventDefault();
                }}
              />
            }
          >
            Pin details
            <PanelRight aria-hidden />
          </Button>
        )}
      </BlogPinActions>
    </>
  );

  const galleryBlock =
    pinPhotos.length > 0 || photoPlaceholders > 0 ? (
      embedded ? (
        <MapBlogSidePanelGallery>
          <PinPhotoGallery
            items={galleryItems}
            loadingPlaceholders={photoPlaceholders}
            balanceArea
            rowPreset="blog-panel"
            rowAlign="pin-content"
            onOpen={openPhoto}
          />
        </MapBlogSidePanelGallery>
      ) : (
        <BlogPinGallery>
          <PinPhotoGallery
            items={galleryItems}
            loadingPlaceholders={photoPlaceholders}
            balanceArea
            onOpen={openPhoto}
          />
        </BlogPinGallery>
      )
    ) : null;

  return (
    <li
      ref={pinEntryRef}
      data-blog-pin-id={t.id}
      onMouseEnter={
        embedded && onPinHover
          ? () => {
              const titleAnchor = titleAnchorRef.current;
              const pinEntry = pinEntryRef.current;
              if (titleAnchor && pinEntry) {
                onPinHover(t.id, { lineAnchor: titleAnchor, pinEntry });
              }
            }
          : undefined
      }
      onMouseLeave={embedded ? onPinHoverEnd : undefined}
    >
      <article>
        {embedded ? (
          <MapBlogSidePanelPinBody>{titleBlock}</MapBlogSidePanelPinBody>
        ) : (
          titleBlock
        )}
        {galleryBlock}
        {embedded ? (
          <MapBlogSidePanelPinBody>{actionsBlock}</MapBlogSidePanelPinBody>
        ) : (
          actionsBlock
        )}
      </article>
    </li>
  );
});
