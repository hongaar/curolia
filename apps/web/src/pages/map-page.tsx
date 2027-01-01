import { MapViewInitialLoader } from "@/components/layout/map-view-initial-loader";
import { ExploreDetailSideSheet } from "@/components/map/explore-detail-side-sheet";
import { MapBlogPanel } from "@/components/map/map-blog-panel";
import { MapGalleryPanel } from "@/components/map/map-gallery-panel";
import { MapPageControls } from "@/components/map/map-page-controls";
import {
  MapPanelPinConnectorOverlay,
  type MapPanelPinConnectorAnchor,
} from "@/components/map/map-panel-pin-connector";
import {
  MapPointerContextMenu,
  type MapPointerContextMenuTarget,
} from "@/components/map/map-pointer-context-menu";
import { MapQuickSettingsBottomSheet } from "@/components/map/map-quick-settings-bottom-sheet";
import { MapQuickSettingsSideSheet } from "@/components/map/map-quick-settings-side-sheet";
import { MapSlugAccessBlocked } from "@/components/map/map-slug-access-blocked";
import { PinDetailSideSheet } from "@/components/map/pin-detail-side-sheet";
import {
  PinMap,
  type PinCollisionClickPayload,
  type PinMapHandle,
} from "@/components/map/pin-map";
import {
  PinMapCollisionPicker,
  type PinMapCollisionPickerState,
} from "@/components/map/pin-map-collision-picker";
import { PinMapQuickAddDialog } from "@/components/pins/pin-map-quick-add-dialog";
import { TagEntityLabelInput } from "@/components/pins/tag-entity-label-input";
import { useMapPins } from "@/hooks/use-map-pins";
import { useExplore } from "@/hooks/use-explore";
import { useExploreMapResults } from "@/hooks/use-explore-results";
import { useMapMemberRole } from "@/hooks/use-map-access";
import { useMapOwnerCard } from "@/hooks/use-map-owner-card";
import { useMapPanelPinFocus } from "@/hooks/use-map-panel-pin-focus";
import { pinCoverPhoto } from "@/lib/pin-cover";
import { findMapPanelPinConnectorAnchor } from "@/lib/scroll-map-panel-to-pin";
import { useMapPanelPinHoverSync } from "@/hooks/use-map-panel-pin-hover-sync";
import { useMapPinPanel } from "@/hooks/use-map-pin-panel";
import { useMapSlugRouteSync } from "@/hooks/use-map-slug-route-sync";
import { useMapViewAccess } from "@/hooks/use-map-view-access";
import { useMaxSm } from "@/hooks/use-max-sm";
import { useMinMd } from "@/hooks/use-min-md";
import { useNativeShareLink } from "@/hooks/use-native-share-link";
import { useMapViewPageTitle } from "@/hooks/use-page-title";
import { pinPageTitle } from "@/lib/page-title";
import { usePublicMapCrawlerBlockMeta } from "@/hooks/use-public-map-crawler-block-meta";
import {
  resolvePinMapBasemap,
  useQuickSettingsBasemapDraft,
} from "@/hooks/use-quick-settings-basemap-draft";
import { useRecordMapVisit } from "@/hooks/use-record-map-visit";
import { useSearchParamsPreservingHash } from "@/hooks/use-search-params-preserving-hash";
import { mapViewSegmentFromPathname, pinEditHref } from "@/lib/app-paths";
import { createPinAtLocation } from "@/lib/create-pin-at-location";
import {
  mapCameraWithBoundsEqual,
  viewportFromCamera,
  type MapCameraWithBounds,
} from "@/lib/explore-viewport";
import { invalidateHomeFeed } from "@/lib/home-feed";
import {
  readStoredMapCamera,
  writeStoredMapCamera,
} from "@/lib/map-camera-storage";
import {
  MAP_SHEET_SNAP_POINTS,
  measureMapPanelInset,
} from "@/lib/map-panel-inset";
import {
  mapPanelPinHash,
  parseMapPanelPinHash,
} from "@/lib/map-panel-pin-hash";
import { normalizeShowPinRoute } from "@/lib/map-pin-route";
import { mapRouteForMap } from "@/lib/map-route";
import {
  applyFilterTagsToSearchParams,
  applyMapCameraToSearchParams,
  applySelectedPinToSearchParams,
  bboxToSyncKey,
  camerasCloseEnough,
  cameraToSyncKey,
  normalizeCameraForUrl,
  parseMapBboxFromSearchParams,
  parseMapCameraFromSearchParams,
  parseSelectedPinTokenFromSearchParams,
  resolveFilterTagIdsFromSearchParams,
  resolvePinIdFromMapToken,
  stripMapBboxFromSearchParams,
  type MapCamera,
} from "@/lib/map-view-params";
import {
  looksLikePastedLocation,
  resolvePastedLocation,
} from "@/lib/pasted-location";
import { pinDetailSideSheetTitle } from "@/lib/pin-detail-side-sheet-title";
import {
  fileFromClipboardData,
  isPinFormPasteTarget,
  isPinFormTextEntryPasteTarget,
  urlFromClipboardData,
} from "@/lib/pin-form-clipboard";
import { createPinFromLinkMetadata } from "@/lib/pin-from-link";
import { fetchLinkMetadata } from "@/lib/pin-links";
import { featureFlags } from "@/lib/feature-flags";
import { EMPTY_EXPLORE_LAYER } from "@/lib/pin-map-explore-layer";
import type { PlaceMapHighlight } from "@/lib/pin-map-place-highlight";
import { pinRouteColor } from "@/lib/pin-map-route-colors";
import { hasPinTravelSequence, pinSequenceTagColor } from "@/lib/pin-sequence";
import { filterPinsByTags } from "@/lib/pin-with-tags";
import { randomPresetTagColor } from "@/lib/preset-pin-tag-colors";
import { relocatePinAtLocation } from "@/lib/relocate-pin-at-location";
import { resolvePinByMapSlug } from "@/lib/resolve-pin-slug";
import { isStackRoute } from "@/lib/stack-routes";
import { supabase } from "@/lib/supabase";
import { useMapPinsPhotosSignedUrls } from "@/lib/use-pin-photos";
import { useGlobalSearchPlace } from "@/providers/global-search-place-provider";
import { useMap } from "@/providers/map-context";
import type { Pin, Tag } from "@/types/database";
import type { ExploreResultEntry } from "@curolia/plugin-contract";
import { BottomSheet } from "@curolia/ui/bottom-sheet";
import { Button } from "@curolia/ui/button";
import {
  Dialog,
  DialogBody,
  DialogContent,
  DialogFooter,
  DialogFormStack,
  DialogHeader,
  DialogTitle,
} from "@curolia/ui/dialog";
import {
  MapBlogSidePanel,
  MapBlogSidePanelScrim,
  MapHost,
  MapLayer,
  MapPageRoot,
  MapSidePanel,
  MapVignette,
  useMapTimelinePhase,
} from "@curolia/ui/map";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import {
  lazy,
  Suspense,
  useCallback,
  useEffect,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
  type SetStateAction,
} from "react";
import {
  readTimelineExpanded,
  writeTimelineExpanded,
} from "@/lib/map-timeline-storage";
import { usePublishMapQuickSettings } from "@/lib/map-quick-settings-slot";
import { whenIdle } from "@/lib/preload-app-area";
import { useLocation, useNavigate, useParams } from "react-router-dom";
import { toast } from "sonner";

// Few maps show a timeline, so its handle and styles stay out of the map's first load.
const loadMapTimeline = () => import("@curolia/ui/map-timeline");

const MapTimelineHandle = lazy(() =>
  loadMapTimeline().then((m) => ({ default: m.MapTimelineHandle })),
);

const MapTimelineDock = lazy(() =>
  loadMapTimeline().then((m) => ({ default: m.MapTimelineDock })),
);

const loadMapTimelinePanel = () =>
  import("@/components/map/map-timeline-panel");

const MapTimelinePanel = lazy(() =>
  loadMapTimelinePanel().then((m) => ({
    default: m.MapTimelinePanel,
  })),
);

const PinFormDialog = lazy(() =>
  import("@/components/pins/pin-form-dialog").then((m) => ({
    default: m.PinFormDialog,
  })),
);

/**
 * CSS value passed to MapLayer's --map-panel-right — mirrors the sidePanel
 * `width: clamp(24rem, 35%, 40rem)` so the map controls shift by the same amount.
 */
const PANEL_RIGHT_WIDTH_CSS = "clamp(24rem, 35%, 40rem)";

/** Desktop blog side panel — two thirds of the viewport width. */
const BLOG_PANEL_WIDTH_CSS = "66.67%";

export function MapPage() {
  const qc = useQueryClient();
  const isWideEnough = useMinMd();
  const isMobile = useMaxSm();
  const navigate = useNavigate();
  const location = useLocation();
  const isBlogView = mapViewSegmentFromPathname(location.pathname) === "blog";
  const isGalleryView =
    mapViewSegmentFromPathname(location.pathname) === "gallery";
  const [timelineExpanded, setTimelineExpanded] =
    useState(readTimelineExpanded);
  const onTimelineExpandedChange = useCallback((expanded: boolean) => {
    setTimelineExpanded(expanded);
    writeTimelineExpanded(expanded);
  }, []);
  const showBlogPanel = isBlogView && isWideEnough;
  const showGalleryPanel = isGalleryView && isWideEnough;
  const showContentSidePanel = showBlogPanel || showGalleryPanel;
  const stackCoversMap =
    typeof window !== "undefined" && isStackRoute(window.location.pathname);
  const visibleContentPanelView: "blog" | "gallery" | null = showGalleryPanel
    ? "gallery"
    : showBlogPanel
      ? "blog"
      : null;
  const [contentPanelLayoutPersist, setContentPanelLayoutPersist] =
    useState(showContentSidePanel);
  const [stashedContentPanelView, setStashedContentPanelView] = useState<
    "blog" | "gallery" | null
  >(visibleContentPanelView);

  if (showContentSidePanel && !contentPanelLayoutPersist) {
    setContentPanelLayoutPersist(true);
  }
  if (
    visibleContentPanelView !== null &&
    visibleContentPanelView !== stashedContentPanelView
  ) {
    setStashedContentPanelView(visibleContentPanelView);
  }

  const contentPanelLayoutActive =
    showContentSidePanel || contentPanelLayoutPersist;
  const contentPanelView =
    visibleContentPanelView ??
    (contentPanelLayoutActive ? stashedContentPanelView : null);

  const contentSidePanelRef = useRef<HTMLDivElement>(null);
  const contentScrollRef = useRef<HTMLDivElement>(null);
  const hashFocusKeyRef = useRef<string | null>(null);
  const connectorAnchorRef = useRef<MapPanelPinConnectorAnchor | null>(null);
  const suspendContentPanRef = useRef(false);
  const { profileSlug, mapSlug } = useParams<{
    profileSlug: string;
    mapSlug: string;
  }>();
  useMapSlugRouteSync(profileSlug, mapSlug);
  useMapViewAccess();
  const mapRef = useRef<PinMapHandle>(null);
  const [searchParams, setSearchParams] = useSearchParamsPreservingHash();
  const bboxFromUrl = useMemo(
    () => parseMapBboxFromSearchParams(searchParams),
    [searchParams],
  );
  const cameraFromUrl = useMemo(
    () => parseMapCameraFromSearchParams(searchParams),
    [searchParams],
  );
  const {
    activeMapId,
    activeMap,
    loading: mapLoading,
    routeMapStatus,
    publicView,
  } = useMap();
  const activeMapRoute = useMemo(
    () => (activeMap ? mapRouteForMap(activeMap) : null),
    [activeMap],
  );
  const { canEdit: memberCanEdit, isOwner } = useMapMemberRole(activeMapId);
  const canEdit = !publicView && memberCanEdit;
  useRecordMapVisit(activeMapId);
  usePublicMapCrawlerBlockMeta(activeMap, publicView);
  const { profile: ownerProfile, show: showOwnerCard } = useMapOwnerCard();
  const {
    expanded: exploreExpanded,
    activeCategories: exploreActiveCategories,
    focusedCategoryId: exploreFocusedCategoryId,
    filterValuesByCategory: exploreFilterValuesByCategory,
    toggleExpanded: toggleExploreExpanded,
    toggleCategory: toggleExploreCategory,
    selectCategory: selectExploreCategory,
    selectedEntry: exploreSelectedEntry,
    setSelectedEntry: setExploreSelectedEntry,
  } = useExplore();
  const [exploreViewport, setExploreViewport] =
    useState<MapCameraWithBounds | null>(null);
  const exploreViewportQuery = useMemo(
    () =>
      exploreViewport
        ? viewportFromCamera(exploreViewport, exploreViewport.bounds)
        : null,
    [exploreViewport],
  );
  const exploreMapResultsQuery = useExploreMapResults(
    exploreActiveCategories,
    exploreFilterValuesByCategory,
    exploreViewportQuery,
  );
  const exploreMapEntries =
    exploreActiveCategories.length > 0
      ? (exploreMapResultsQuery.data ?? EMPTY_EXPLORE_LAYER.entries)
      : EMPTY_EXPLORE_LAYER.entries;
  const exploreLayer = useMemo(
    () => ({
      entries: exploreMapEntries,
      selectedEntryId: exploreSelectedEntry?.id ?? null,
    }),
    [exploreMapEntries, exploreSelectedEntry?.id],
  );
  const exploreResultsFetching = exploreMapResultsQuery.isFetching;
  const onGenerateExploreRoutes = useCallback(() => {
    void exploreMapResultsQuery.refetch();
  }, [exploreMapResultsQuery]);
  const [quickSettingsOpen, setQuickSettingsOpen] = useState(false);
  const {
    draft: quickSettingsBasemapDraft,
    setDraft: setQuickSettingsBasemapDraft,
  } = useQuickSettingsBasemapDraft(activeMap, activeMapId);
  const quickSettingsPanelRef = useRef<HTMLDivElement>(null);
  const exploreSidePanelRef = useRef<HTMLDivElement>(null);
  const prevMapIdRef = useRef<string | null>(null);
  const mapFitGenerationRef = useRef(0);
  const [mapFitGeneration, setMapFitGeneration] = useState(0);
  const [mapFitResolvedGeneration, setMapFitResolvedGeneration] = useState(0);
  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;
    const vp = map.getExploreViewport();
    if (!vp) return;
    setExploreViewport((prev) =>
      prev && mapCameraWithBoundsEqual(prev, vp) ? prev : vp,
    );
  }, [activeMapId, mapFitResolvedGeneration]);
  useLayoutEffect(() => {
    mapFitGenerationRef.current = mapFitGeneration;
  }, [mapFitGeneration]);
  useLayoutEffect(() => {
    const prev = prevMapIdRef.current;
    const switchedMap =
      prev !== null && activeMapId !== null && prev !== activeMapId;
    const firstLoadWithoutCamera =
      prev === null &&
      activeMapId !== null &&
      !cameraFromUrl &&
      !bboxFromUrl &&
      !readStoredMapCamera(activeMapId);
    if (switchedMap || firstLoadWithoutCamera) {
      setMapFitGeneration((g) => g + 1);
    }
    prevMapIdRef.current = activeMapId;
  }, [activeMapId, cameraFromUrl, bboxFromUrl]);

  const cameraIdleTimerRef = useRef<ReturnType<typeof setTimeout> | undefined>(
    undefined,
  );
  /** Authoritative ?pin= token for URL sync — avoids resurrecting pin from stale search prev. */
  const sidebarPinTokenRef = useRef<string | null>(null);
  const renderedPathnameRef = useRef(location.pathname);
  useLayoutEffect(() => {
    renderedPathnameRef.current = location.pathname;
  }, [location.pathname]);
  /** Latest camera parsed from URL — used to avoid idle sync clobbering search deep links. */
  const cameraFromUrlRef = useRef<MapCamera | null>(null);
  const {
    selectedPlace: globalSearchPlace,
    registerAddPinFromPlaceHandler,
    registerPanelPinFocusHandler,
  } = useGlobalSearchPlace();
  const globalSearchPlaceHighlight = useMemo((): PlaceMapHighlight | null => {
    if (!globalSearchPlace) return null;
    return {
      lng: globalSearchPlace.lng,
      lat: globalSearchPlace.lat,
      bbox: globalSearchPlace.bbox,
    };
  }, [globalSearchPlace]);

  const [quickAddPin, setQuickAddPin] = useState<Pin | null>(null);
  const [quickAddAnchorScreen, setQuickAddAnchorScreen] = useState<{
    x: number;
    y: number;
  } | null>(null);
  const [fullEditPin, setFullEditPin] = useState<Pin | null>(null);
  const [pointerContextMenu, setPointerContextMenu] =
    useState<MapPointerContextMenuTarget | null>(null);
  const [relocatePinId, setRelocatePinId] = useState<string | null>(null);
  const [pinCollisionPicker, setPinCollisionPicker] =
    useState<PinMapCollisionPickerState | null>(null);
  const [tagDialogOpen, setTagDialogOpen] = useState(false);
  const [panelPinFocusRequest, setPanelPinFocusRequest] = useState<{
    pinId: string;
    nonce: number;
    behavior: "smooth" | "auto";
  } | null>(null);
  const [tagEditTarget, setTagEditTarget] = useState<Tag | null>(null);
  const [newTagName, setNewTagName] = useState("");
  const [newTagColor, setNewTagColor] = useState(randomPresetTagColor);
  const [newTagEmoji, setNewTagEmoji] = useState("");
  const linkPasteBusyRef = useRef(false);
  useEffect(() => {
    return () => clearTimeout(cameraIdleTimerRef.current);
  }, []);

  const openQuickAddForPin = useCallback(
    (row: Pin, lng: number, lat: number) => {
      const show = () => {
        const p = mapRef.current?.lngLatToScreen(lng, lat);
        setQuickAddAnchorScreen(p ?? null);
        setQuickAddPin(row);
      };
      mapRef.current?.panToLocationIfOutsideView(lng, lat, show);
      if (!mapRef.current) show();
    },
    [],
  );

  const createPinFromSharedLink = useCallback(
    (url: string) => {
      if (!activeMapId || !canEdit || linkPasteBusyRef.current) return;
      linkPasteBusyRef.current = true;
      void (async () => {
        try {
          const meta = await fetchLinkMetadata(url);
          if (!meta.location) {
            toast.message("No location found in this link.");
            return;
          }
          const pin = await createPinFromLinkMetadata({
            mapId: activeMapId,
            meta,
          });
          toast.success("Pin created");
          await qc.invalidateQueries({ queryKey: ["pins", activeMapId] });
          setSearchParams(
            (prev) => applySelectedPinToSearchParams(prev, null),
            {
              replace: true,
            },
          );
          openQuickAddForPin(pin, pin.lng, pin.lat);
        } catch (err) {
          toast.error(
            err instanceof Error
              ? err.message
              : "Could not create pin from link.",
          );
        } finally {
          linkPasteBusyRef.current = false;
        }
      })();
    },
    [activeMapId, canEdit, openQuickAddForPin, qc, setSearchParams],
  );

  const createPinFromPastedLocation = useCallback(
    (text: string) => {
      if (!activeMapId || !canEdit || linkPasteBusyRef.current) return;
      linkPasteBusyRef.current = true;
      void (async () => {
        try {
          const camera = mapRef.current?.getCurrentCamera();
          const location = await resolvePastedLocation(text, {
            mapCenter: camera ? { lat: camera.lat, lng: camera.lng } : null,
          });
          if (!location) {
            toast.message("Could not read coordinates from clipboard.");
            return;
          }
          const pin = await createPinAtLocation({
            mapId: activeMapId,
            lat: location.lat,
            lng: location.lng,
            zoom: camera?.zoom ?? 12,
          });
          toast.success("Pin created");
          await qc.invalidateQueries({ queryKey: ["pins", activeMapId] });
          invalidateHomeFeed(qc);
          setSearchParams(
            (prev) => applySelectedPinToSearchParams(prev, null),
            { replace: true },
          );
          openQuickAddForPin(pin, location.lng, location.lat);
        } catch (err) {
          toast.error(
            err instanceof Error
              ? err.message
              : "Could not create pin from coordinates.",
          );
        } finally {
          linkPasteBusyRef.current = false;
        }
      })();
    },
    [activeMapId, canEdit, openQuickAddForPin, qc, setSearchParams],
  );

  useNativeShareLink(createPinFromSharedLink);

  useEffect(() => {
    const onPaste = (e: ClipboardEvent) => {
      const data = e.clipboardData;
      if (!data) return;
      if (isPinFormTextEntryPasteTarget(e.target)) return;
      if (isPinFormPasteTarget(e.target)) return;
      if (fileFromClipboardData(data)) return;
      const text = data.getData("text/plain");
      const url = urlFromClipboardData(data);
      if (url) {
        e.preventDefault();
        createPinFromSharedLink(url);
        return;
      }
      if (!looksLikePastedLocation(text)) return;
      e.preventDefault();
      createPinFromPastedLocation(text);
    };
    window.addEventListener("paste", onPaste);
    return () => window.removeEventListener("paste", onPaste);
  }, [createPinFromPastedLocation, createPinFromSharedLink]);

  const pinsQuery = useMapPins(activeMapId, { enabled: !mapLoading });

  const tagsQuery = useQuery({
    queryKey: ["tags", activeMapId],
    queryFn: async () => {
      if (!activeMapId) return [];
      const { data, error } = await supabase
        .from("tags")
        .select("*")
        .eq("map_id", activeMapId)
        .order("name");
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
  const setFilterTagIds = useCallback(
    (action: SetStateAction<Set<string>>) => {
      setSearchParams(
        (prev) => {
          const current = resolveFilterTagIdsFromSearchParams(prev, tags);
          const next = typeof action === "function" ? action(current) : action;
          return applyFilterTagsToSearchParams(prev, next, tags);
        },
        { replace: true },
      );
    },
    [tags, setSearchParams],
  );

  const openNewTagDialog = () => {
    setTagEditTarget(null);
    setNewTagName("");
    setNewTagColor(randomPresetTagColor());
    setNewTagEmoji("");
    setTagDialogOpen(true);
  };

  const openEditTagDialog = (tag: Tag) => {
    setTagEditTarget(tag);
    setNewTagName(tag.name);
    setNewTagColor(tag.color);
    setNewTagEmoji(tag.icon_emoji ?? "");
    setTagDialogOpen(true);
  };

  const pins = useMemo(() => pinsQuery.data ?? [], [pinsQuery.data]);

  const pinIdsWithPhotos = useMemo(
    () => pins.filter((p) => (p.photos?.length ?? 0) > 0).map((p) => p.id),
    [pins],
  );
  const { photosByPinId, signedUrlByPhotoId } = useMapPinsPhotosSignedUrls(
    activeMapId ?? undefined,
    pinIdsWithPhotos,
  );
  const photoUrlByPinId = useMemo(() => {
    const out: Record<string, string> = {};
    for (const [pinId, list] of photosByPinId) {
      const cover = pinCoverPhoto(list);
      const url = cover ? signedUrlByPhotoId[cover.id] : undefined;
      if (url) out[pinId] = url;
    }
    return out;
  }, [photosByPinId, signedUrlByPhotoId]);

  // Tag filters do not count, so the handle stays put while filtering. While
  // another map's pins load, an expanded timeline stays.
  const timelineAvailable =
    featureFlags.timelineView &&
    mapViewSegmentFromPathname(location.pathname) === "map" &&
    (pinsQuery.isPending
      ? timelineExpanded
      : pins.some((pin) => Boolean(pin.date)));
  const timelinePhase = useMapTimelinePhase(
    timelineAvailable && timelineExpanded,
  );
  const showTimeline = timelinePhase !== "collapsed";
  useEffect(() => {
    if (!timelineAvailable) return;
    // Ready before the handle is used, but after the map itself has loaded.
    let cancelIdle: (() => void) | undefined;
    const timer = setTimeout(() => {
      cancelIdle = whenIdle(() => {
        void loadMapTimelinePanel().catch(() => undefined);
      });
    }, 1500);
    return () => {
      clearTimeout(timer);
      cancelIdle?.();
    };
  }, [timelineAvailable]);

  const activeRelocatePinId =
    relocatePinId && pins.some((p) => p.id === relocatePinId)
      ? relocatePinId
      : null;

  const showPinRoute = useMemo(
    () =>
      normalizeShowPinRoute(activeMap?.show_pin_route) &&
      hasPinTravelSequence(pins),
    [activeMap?.show_pin_route, pins],
  );

  const pinsReadyForMapFit =
    Boolean(activeMapId) && !mapLoading && !pinsQuery.isPending;
  const visiblePinsForFit = useMemo(
    () => filterPinsByTags(pins, filterTagIds),
    [pins, filterTagIds],
  );

  const mapFitPending = mapFitGeneration > mapFitResolvedGeneration;
  const mapFitCanResolve =
    Boolean(cameraFromUrl) ||
    (pinsReadyForMapFit && visiblePinsForFit.length === 0);
  const awaitingMapFit = mapFitPending && !mapFitCanResolve;
  /** Read by idle URL sync: resize/idle during a map switch must not write the previous map's camera. */
  const mapFitPendingRef = useRef(mapFitPending);
  useLayoutEffect(() => {
    mapFitPendingRef.current = mapFitPending;
    if (mapFitPending) clearTimeout(cameraIdleTimerRef.current);
  }, [mapFitPending]);

  useEffect(() => {
    if (!mapFitPending || !mapFitCanResolve) return;
    queueMicrotask(() => {
      setMapFitResolvedGeneration(mapFitGeneration);
    });
  }, [mapFitPending, mapFitCanResolve, mapFitGeneration]);

  const resolvedInitialCamera = useMemo((): MapCamera | null => {
    if (awaitingMapFit) return null;
    if (cameraFromUrl) return cameraFromUrl;
    if (bboxFromUrl) {
      return normalizeCameraForUrl({
        lat: (bboxFromUrl.south + bboxFromUrl.north) / 2,
        lng: (bboxFromUrl.west + bboxFromUrl.east) / 2,
        zoom: 10,
      });
    }
    return readStoredMapCamera(activeMapId);
  }, [awaitingMapFit, cameraFromUrl, bboxFromUrl, activeMapId]);
  const cameraSyncKey = useMemo(() => {
    if (awaitingMapFit) return "";
    if (bboxFromUrl) return `url:bbox:${bboxToSyncKey(bboxFromUrl)}`;
    if (cameraFromUrl) return `url:${cameraToSyncKey(cameraFromUrl)}`;
    if (resolvedInitialCamera)
      return `init:${cameraToSyncKey(resolvedInitialCamera)}`;
    return "";
  }, [awaitingMapFit, bboxFromUrl, cameraFromUrl, resolvedInitialCamera]);

  useEffect(() => {
    if (!awaitingMapFit) return;
    if (parseSelectedPinTokenFromSearchParams(searchParams)) return;
    if (!pinsReadyForMapFit) return;
    if (visiblePinsForFit.length === 0) return;

    const generation = mapFitGenerationRef.current;

    // Blog/gallery panel overlays the map's right side; fit inside the visible strip.
    const contentPanelWidth = contentPanelLayoutActive
      ? contentSidePanelRef.current?.offsetWidth
      : undefined;
    mapRef.current?.fitVisiblePins({
      panelInset: contentPanelWidth ? { right: contentPanelWidth } : undefined,
      onSettled: () => {
        setMapFitResolvedGeneration(generation);
      },
    });
  }, [
    awaitingMapFit,
    searchParams,
    pinsReadyForMapFit,
    visiblePinsForFit.length,
    activeMapId,
    contentPanelLayoutActive,
  ]);

  const sidebarPinToken = useMemo(
    () => parseSelectedPinTokenFromSearchParams(searchParams),
    [searchParams],
  );
  const sidebarPinId = useMemo(
    () => resolvePinIdFromMapToken(sidebarPinToken, pins),
    [sidebarPinToken, pins],
  );
  const hashPinToken = useMemo(
    () => parseMapPanelPinHash(location.hash),
    [location.hash],
  );
  const hashPinId = useMemo(
    () => resolvePinIdFromMapToken(hashPinToken, pins),
    [hashPinToken, pins],
  );

  useLayoutEffect(() => {
    sidebarPinTokenRef.current = sidebarPinToken;
  }, [sidebarPinToken]);

  useLayoutEffect(() => {
    cameraFromUrlRef.current = cameraFromUrl;
  }, [cameraFromUrl]);

  const clearCameraIdleTimer = useCallback(() => {
    clearTimeout(cameraIdleTimerRef.current);
  }, []);

  const {
    panelPinId,
    mapSelectedPinId,
    showSidePanel,
    sidePanelRef,
    sidePanelAnimateIn,
    panelPopupRef,
    bottomSheetDismissRef,
    bottomSheetOpen,
    bottomSheetPinId,
    setBottomSheetOpen,
    collisionPopupRef,
    userDismissedRef,
    beginPanelDismiss,
    finishPanelClose: onClosePinMapPopover,
    onCollisionDismissStart,
    onCollisionOpen,
    onCollisionClose,
    onPinSelectFromMap,
    onCollisionPinPick,
    syncCollisionPanelCamera,
    setSidePanelAnimateIn,
  } = useMapPinPanel({
    mapRef,
    isWideEnough,
    sidebarPinId,
    sidebarPinToken,
    sidebarPinTokenRef,
    pins,
    pinsLoading: pinsQuery.isPending,
    pinsFetching: pinsQuery.isFetching,
    setSearchParams,
    clearCameraIdleTimer,
    activeMapId,
    panelInsetMeasureRef: contentPanelLayoutActive
      ? contentSidePanelRef
      : undefined,
    persistentPanelOpen: contentPanelLayoutActive,
  });

  const openPin = panelPinId
    ? pins.find((pin) => pin.id === panelPinId)
    : undefined;
  useMapViewPageTitle(openPin ? pinPageTitle(openPin.title) : null);

  const { hoverPinId, onPinHover, onPinHoverEnd } = useMapPanelPinHoverSync({
    // A searched place or a new pin holds the camera; hovering must not pan off.
    enabled:
      (showContentSidePanel || showTimeline) &&
      !showSidePanel &&
      !globalSearchPlace &&
      !quickAddPin,
    sidePanelRef: contentSidePanelRef,
    mapRef,
    pins: visiblePinsForFit,
    mapId: activeMapId ?? undefined,
    mapFitReady: !awaitingMapFit,
    suspendPanRef: suspendContentPanRef,
    onlyPanOutsideView: showTimeline,
  });

  const contentPanelMode = showBlogPanel ? "blog" : "gallery";
  const { focusedPinId } = useMapPanelPinFocus({
    enabled:
      showContentSidePanel &&
      panelPinFocusRequest != null &&
      hashPinId != null &&
      !stackCoversMap,
    pinId: panelPinFocusRequest?.pinId,
    mode: contentPanelMode,
    scrollRootRef: contentScrollRef,
    focusNonce: panelPinFocusRequest?.nonce ?? 0,
    behavior: panelPinFocusRequest?.behavior ?? "auto",
    contentReady: Boolean(activeMapId) && !mapLoading && !pinsQuery.isPending,
  });

  useLayoutEffect(() => {
    if (!hashPinToken || stackCoversMap) return;
    window.scrollTo(0, 0);
    document.documentElement.scrollTop = 0;
    document.body.scrollTop = 0;
  }, [hashPinToken, stackCoversMap]);

  useLayoutEffect(() => {
    if (!showContentSidePanel || stackCoversMap || !hashPinId) return;
    if (hashFocusKeyRef.current === hashPinId) return;
    hashFocusKeyRef.current = hashPinId;
    setPanelPinFocusRequest((prev) => ({
      pinId: hashPinId,
      nonce: (prev?.nonce ?? 0) + 1,
      behavior: "auto",
    }));
  }, [hashPinId, showContentSidePanel, stackCoversMap]);

  const handlePanelPinHover = useCallback(
    (pinId: string, anchor: MapPanelPinConnectorAnchor) => {
      connectorAnchorRef.current = anchor;
      onPinHover(pinId);
    },
    [onPinHover],
  );

  const handlePanelPinHoverEnd = useCallback(() => {
    connectorAnchorRef.current = null;
    onPinHoverEnd();
  }, [onPinHoverEnd]);

  const hoverPin = useMemo(
    () => pins.find((pin) => pin.id === hoverPinId) ?? null,
    [pins, hoverPinId],
  );

  // Hovering a different panel item ends the map-selected active state.
  const [dismissedFocusNonce, setDismissedFocusNonce] = useState<number | null>(
    null,
  );
  const focusNonce = panelPinFocusRequest?.nonce ?? 0;
  if (
    hoverPinId != null &&
    focusedPinId != null &&
    hoverPinId !== focusedPinId &&
    dismissedFocusNonce !== focusNonce
  ) {
    setDismissedFocusNonce(focusNonce);
  }
  // Also drop DOM focus from the clicked pin's card so its focus ring clears.
  useEffect(() => {
    if (dismissedFocusNonce == null || dismissedFocusNonce !== focusNonce) {
      return;
    }
    const focused = document.activeElement;
    if (
      focused instanceof HTMLElement &&
      contentSidePanelRef.current?.contains(focused)
    ) {
      focused.blur();
    }
  }, [dismissedFocusNonce, focusNonce]);
  const panelActivePinId =
    showContentSidePanel &&
    !stackCoversMap &&
    dismissedFocusNonce !== focusNonce
      ? focusedPinId
      : null;
  // Hover wins; otherwise keep the line on the pin selected from the map.
  const connectorPin = useMemo(() => {
    if (hoverPin) return hoverPin;
    return pins.find((pin) => pin.id === panelActivePinId) ?? null;
  }, [hoverPin, pins, panelActivePinId]);
  const connectorFromHover = hoverPin != null;
  const getConnectorAnchor = useCallback(() => {
    if (connectorFromHover) return connectorAnchorRef.current;
    if (!connectorPin) return null;
    return findMapPanelPinConnectorAnchor(
      contentScrollRef.current,
      connectorPin.id,
      contentPanelMode,
    );
  }, [connectorFromHover, connectorPin, contentPanelMode]);

  const onContentPanelClosed = useCallback(() => {
    setContentPanelLayoutPersist(false);
  }, []);

  const showQuickSettingsPanel =
    quickSettingsOpen &&
    !showSidePanel &&
    isWideEnough &&
    isOwner &&
    !publicView &&
    Boolean(activeMap);

  const mapPanelRightWidth = contentPanelLayoutActive
    ? BLOG_PANEL_WIDTH_CSS
    : showSidePanel && !showQuickSettingsPanel
      ? PANEL_RIGHT_WIDTH_CSS
      : showQuickSettingsPanel
        ? PANEL_RIGHT_WIDTH_CSS
        : undefined;

  const quickSettingsStyleActive = quickSettingsOpen && !showSidePanel;
  const { preset: pinMapStyle, options: pinMapStyleOptions } =
    resolvePinMapBasemap({
      activeMap,
      quickSettingsStyleActive,
      draft: quickSettingsBasemapDraft,
    });

  const onFitPins = useCallback(() => {
    // Panels overlay the map's right side, and the blog/gallery panel is wider
    // than the sheets that can open on top of it.
    const panel =
      contentSidePanelRef.current ??
      sidePanelRef.current ??
      exploreSidePanelRef.current ??
      quickSettingsPanelRef.current;
    mapRef.current?.fitVisiblePins({
      panelInset: panel ? measureMapPanelInset("side", panel) : undefined,
    });
  }, [sidePanelRef]);

  const closeQuickSettings = useCallback(() => {
    setQuickSettingsOpen(false);
    if (!showSidePanel && !contentPanelLayoutActive) {
      mapRef.current?.clearPanelPadding();
    }
  }, [showSidePanel, contentPanelLayoutActive]);

  const openQuickSettings = useCallback(() => {
    if (sidebarPinId) onClosePinMapPopover();
    setQuickSettingsOpen(true);
  }, [onClosePinMapPopover, sidebarPinId]);

  const canQuickSettings = Boolean(isOwner) && !publicView;
  usePublishMapQuickSettings(canQuickSettings ? openQuickSettings : null);

  // Blog/gallery open on page load: inset instantly (an ease gets interrupted
  // by the panel's enter animation / initial camera work and lands off-pin).
  const contentPanelInsetInstantRef = useRef(contentPanelLayoutActive);
  useLayoutEffect(() => {
    // The map and panel only mount after `mapLoading`; re-run once they exist.
    if (mapLoading) return;
    if (!contentPanelLayoutActive) {
      mapRef.current?.clearPanelPadding();
      return;
    }
    let frame = 0;
    const applyContentPanelInset = () => {
      const width = contentSidePanelRef.current?.offsetWidth;
      const camera = mapRef.current?.getCurrentCamera();
      // PinMap creates the MapLibre instance in a passive effect, which can
      // land after this frame on first load; retry until it exists.
      if (!width || !camera) {
        frame = requestAnimationFrame(applyContentPanelInset);
        return;
      }
      const instant = contentPanelInsetInstantRef.current;
      contentPanelInsetInstantRef.current = false;
      // A pending map fit already includes the panel inset; panning here
      // would cancel it and ease back to the previous map's camera.
      if (mapFitPendingRef.current) return;
      mapRef.current?.panForPanel(
        camera.lng,
        camera.lat,
        { right: width },
        undefined,
        instant,
      );
    };
    frame = requestAnimationFrame(applyContentPanelInset);
    return () => cancelAnimationFrame(frame);
  }, [contentPanelLayoutActive, mapLoading]);

  useLayoutEffect(() => {
    // Blog/gallery already inset the map; the settings sheet overlays it.
    if (!showQuickSettingsPanel || contentPanelLayoutActive) return;
    const applyQuickSettingsPanelInset = () => {
      const inset = measureMapPanelInset("side", quickSettingsPanelRef.current);
      const camera = mapRef.current?.getCurrentCamera();
      if (!camera) return;
      mapRef.current?.panForPanel(camera.lng, camera.lat, inset);
    };
    requestAnimationFrame(applyQuickSettingsPanelInset);
  }, [showQuickSettingsPanel, contentPanelLayoutActive]);

  const onClosePinCollisionPicker = useCallback(() => {
    onCollisionClose();
    setPinCollisionPicker(null);
  }, [onCollisionClose]);

  const onPinCollisionClick = useCallback(
    (payload: PinCollisionClickPayload) => {
      setQuickAddPin(null);
      setQuickAddAnchorScreen(null);
      const zoomed = mapRef.current?.fitCollisionPins(payload.pinIds) ?? false;
      if (!zoomed) {
        onCollisionOpen(payload.lng, payload.lat);
        setPinCollisionPicker({
          pinIds: payload.pinIds,
          lng: payload.lng,
          lat: payload.lat,
          clickedPinId: payload.clickedPinId,
        });
        setSidePanelAnimateIn(false);
        setSearchParams((prev) => applySelectedPinToSearchParams(prev, null), {
          replace: true,
        });
      }
      mapRef.current?.invalidatePendingMarkerSelection();
      if (document.activeElement instanceof HTMLElement) {
        document.activeElement.blur();
      }
    },
    [setSearchParams, onCollisionOpen, setSidePanelAnimateIn],
  );

  const focusContentPanelPin = useCallback(
    (pinId: string) => {
      const row = pins.find((pin) => pin.id === pinId);
      const token = row?.slug?.trim() || pinId;
      const nextHash = mapPanelPinHash(token);
      hashFocusKeyRef.current = pinId;
      if (location.hash !== nextHash) {
        navigate(
          {
            pathname: location.pathname,
            search: location.search,
            hash: nextHash,
          },
          { replace: true },
        );
      }
      setPanelPinFocusRequest((prev) => ({
        pinId,
        nonce: (prev?.nonce ?? 0) + 1,
        behavior: "smooth",
      }));
    },
    [location.hash, location.pathname, location.search, navigate, pins],
  );

  const onSelectPin = useCallback(
    (id: string) => {
      setPinCollisionPicker(null);
      setQuickAddPin(null);
      setQuickAddAnchorScreen(null);
      setExploreSelectedEntry(null);
      const row = pins.find((x) => x.id === id);
      const token = row?.slug ?? id;

      onPinSelectFromMap(id, row);
      setSearchParams((prev) => applySelectedPinToSearchParams(prev, token), {
        replace: true,
      });
    },
    [setSearchParams, pins, onPinSelectFromMap, setExploreSelectedEntry],
  );

  const onSelectMapPin = useCallback(
    (id: string) => {
      if (showContentSidePanel) {
        setPinCollisionPicker(null);
        setQuickAddPin(null);
        setQuickAddAnchorScreen(null);
        setExploreSelectedEntry(null);
        if (sidebarPinId) onClosePinMapPopover();
        focusContentPanelPin(id);
        return;
      }
      onSelectPin(id);
    },
    [
      showContentSidePanel,
      sidebarPinId,
      onClosePinMapPopover,
      focusContentPanelPin,
      onSelectPin,
    ],
  );

  const onSelectExploreEntry = useCallback(
    (entry: ExploreResultEntry) => {
      setExploreSelectedEntry(entry);
      onClosePinMapPopover();
      setSearchParams((prev) => applySelectedPinToSearchParams(prev, null), {
        replace: true,
      });
      if (entry.geometry.kind === "point") {
        mapRef.current?.panForPanel(
          entry.geometry.lng,
          entry.geometry.lat,
          isWideEnough ? { right: 360 } : { bottom: 280 },
        );
      }
    },
    [
      setExploreSelectedEntry,
      onClosePinMapPopover,
      setSearchParams,
      isWideEnough,
    ],
  );

  const onExploreEntryClick = useCallback(
    (entryId: string) => {
      const entry =
        exploreMapEntries.find((item) => item.id === entryId) ??
        (exploreSelectedEntry?.id === entryId ? exploreSelectedEntry : null);
      if (entry) onSelectExploreEntry(entry);
    },
    [exploreMapEntries, exploreSelectedEntry, onSelectExploreEntry],
  );

  const onPickCollisionPin = useCallback(
    (id: string) => {
      onCollisionPinPick();
      onSelectMapPin(id);
    },
    [onSelectMapPin, onCollisionPinPick],
  );

  const onCameraIdle = useCallback(
    (c: MapCamera) => {
      clearTimeout(cameraIdleTimerRef.current);
      cameraIdleTimerRef.current = setTimeout(() => {
        // Base MapPage stays mounted under stack routes; skip URL sync while a
        // stack screen is active so we do not navigate back to /map?pin=.
        if (isStackRoute(window.location.pathname)) return;
        // A navigation is still rendering; syncing now would undo it.
        if (window.location.pathname !== renderedPathnameRef.current) return;
        if (mapFitPendingRef.current) return;
        const routeProfile = profileSlug?.trim().toLowerCase();
        const routeMap = mapSlug?.trim().toLowerCase();
        const activeProfile = activeMap?.owner_profile_slug
          ?.trim()
          .toLowerCase();
        const activeSlug = activeMap?.slug?.trim().toLowerCase();
        if (routeMap && activeSlug && routeMap !== activeSlug) return;
        if (routeProfile && activeProfile && routeProfile !== activeProfile) {
          return;
        }
        const normalized = normalizeCameraForUrl(c);
        const pinTok = sidebarPinTokenRef.current;
        const urlCam = cameraFromUrlRef.current;
        if (pinTok && urlCam && !camerasCloseEnough(normalized, urlCam)) return;
        writeStoredMapCamera(activeMapId, normalized);
        setSearchParams(
          (prev) => {
            const prevNoBbox = stripMapBboxFromSearchParams(prev);
            const parsed = parseMapCameraFromSearchParams(prevNoBbox);
            const withPin = applySelectedPinToSearchParams(
              prevNoBbox,
              userDismissedRef.current
                ? null
                : parseSelectedPinTokenFromSearchParams(prevNoBbox),
            );
            const sameCamera =
              parsed && cameraToSyncKey(parsed) === cameraToSyncKey(normalized);
            if (sameCamera) {
              return withPin;
            }
            return applyMapCameraToSearchParams(withPin, normalized);
          },
          { replace: true },
        );
      }, 280);
    },
    [
      activeMapId,
      activeMap,
      profileSlug,
      mapSlug,
      setSearchParams,
      userDismissedRef,
    ],
  );

  useLayoutEffect(() => {
    syncCollisionPanelCamera(pinCollisionPicker);
  }, [pinCollisionPicker, syncCollisionPanelCamera]);

  const onMapContextMenu = useCallback(
    (
      lng: number,
      lat: number,
      zoom: number,
      clientX: number,
      clientY: number,
    ) => {
      if (!canEdit) return;
      setPointerContextMenu({
        type: "map",
        lng,
        lat,
        zoom,
        x: clientX,
        y: clientY,
      });
    },
    [canEdit],
  );

  const onPinContextMenu = useCallback(
    (pinId: string, clientX: number, clientY: number) => {
      setPointerContextMenu({
        type: "pin",
        pinId,
        x: clientX,
        y: clientY,
      });
    },
    [],
  );

  const onRemovePinFromMap = useCallback(
    async (pinId: string) => {
      const { error } = await supabase.from("pins").delete().eq("id", pinId);
      if (error) throw error;
      if (activeMapId) {
        await qc.invalidateQueries({ queryKey: ["pins", activeMapId] });
      }
      invalidateHomeFeed(qc);
      if (sidebarPinId === pinId) {
        onClosePinMapPopover();
      }
      toast.success("Pin deleted");
    },
    [activeMapId, qc, sidebarPinId, onClosePinMapPopover],
  );

  const pinTagIdsFor = useCallback(
    (pinId: string) => {
      const row = pins.find((p) => p.id === pinId);
      return new Set(
        (row?.pin_tags ?? [])
          .map((pt) => pt.tags?.id ?? pt.tag_id)
          .filter((id): id is string => Boolean(id)),
      );
    },
    [pins],
  );

  const onTogglePinTag = useCallback(
    async (pinId: string, tagId: string, checked: boolean) => {
      const { error } = checked
        ? await supabase
            .from("pin_tags")
            .insert({ pin_id: pinId, tag_id: tagId })
        : await supabase
            .from("pin_tags")
            .delete()
            .eq("pin_id", pinId)
            .eq("tag_id", tagId);
      if (error) throw error;
      if (activeMapId) {
        await qc.invalidateQueries({ queryKey: ["pins", activeMapId] });
      }
    },
    [activeMapId, qc],
  );

  const createPinAtCoords = useCallback(
    async (
      lng: number,
      lat: number,
      options?: {
        zoom?: number;
        searchPlace?: Parameters<typeof createPinAtLocation>[0]["searchPlace"];
      },
    ) => {
      if (!activeMapId || !canEdit) return null;
      const row = await createPinAtLocation({
        mapId: activeMapId,
        lat,
        lng,
        zoom: options?.zoom ?? mapRef.current?.getCurrentCamera()?.zoom ?? 12,
        searchPlace: options?.searchPlace,
      });
      toast.success("Pin created");
      await qc.invalidateQueries({ queryKey: ["pins", activeMapId] });
      invalidateHomeFeed(qc);
      return row;
    },
    [activeMapId, canEdit, qc],
  );

  const createPinAndOpenQuickAdd = useCallback(
    async (
      lng: number,
      lat: number,
      options?: {
        zoom?: number;
        searchPlace?: Parameters<typeof createPinAtLocation>[0]["searchPlace"];
      },
    ) => {
      const row = await createPinAtCoords(lng, lat, options);
      if (!row) return null;
      openQuickAddForPin(row, lng, lat);
      return row;
    },
    [createPinAtCoords, openQuickAddForPin],
  );

  const onRelocatePinAt = useCallback(
    async (pinId: string, lng: number, lat: number) => {
      if (!activeMapId || !canEdit) return;
      try {
        await relocatePinAtLocation({ pinId, lat, lng });
        await qc.invalidateQueries({ queryKey: ["pins", activeMapId] });
        await qc.invalidateQueries({ queryKey: ["pin", pinId] });
        await qc.invalidateQueries({ queryKey: ["pin-side-sheet", pinId] });
        setRelocatePinId(null);
        toast.success("Pin moved");
      } catch (e) {
        toast.error(
          e instanceof Error ? e.message : "Could not move this pin.",
        );
      }
    },
    [activeMapId, canEdit, qc],
  );

  const onPlacementClick = useCallback(
    async (lng: number, lat: number, zoom: number) => {
      if (!activeMapId || !canEdit) return;
      setSearchParams((prev) => applySelectedPinToSearchParams(prev, null), {
        replace: true,
      });

      try {
        const row = await createPinAtCoords(lng, lat, { zoom });
        if (!row) return;
        openQuickAddForPin(row, lng, lat);
      } catch (e) {
        toast.error(
          e instanceof Error ? e.message : "Could not create pin here.",
        );
      }
    },
    [
      activeMapId,
      canEdit,
      createPinAtCoords,
      openQuickAddForPin,
      setSearchParams,
    ],
  );

  useEffect(() => {
    if (!sidebarPinToken || !activeMapId) return;
    const routeProfileNorm = profileSlug?.trim().toLowerCase();
    const routeMapNorm = mapSlug?.trim().toLowerCase();
    const activeProfileNorm = activeMap?.owner_profile_slug
      ?.trim()
      .toLowerCase();
    const activeSlugNorm = activeMap?.slug?.trim().toLowerCase();
    if (routeMapNorm && activeSlugNorm && routeMapNorm !== activeSlugNorm) {
      return;
    }
    if (
      routeProfileNorm &&
      activeProfileNorm &&
      routeProfileNorm !== activeProfileNorm
    ) {
      return;
    }
    // While the active map's pins are still loading, do not strip ?pin= — the token may
    // belong to the new map (e.g. global search) and is not in the previous list yet.
    const resolved = resolvePinIdFromMapToken(sidebarPinToken, pins);
    if (pinsQuery.isPending || pinsQuery.isFetching) return;
    if (pins.length === 0) return;
    if (resolved) return;

    let cancelled = false;
    void resolvePinByMapSlug(activeMapId, sidebarPinToken).then((match) => {
      if (cancelled) return;
      if (match?.redirected) {
        setSearchParams(
          (prev) => applySelectedPinToSearchParams(prev, match.canonicalSlug),
          { replace: true },
        );
        return;
      }
      if (match) return;
      setSearchParams((prev) => applySelectedPinToSearchParams(prev, null), {
        replace: true,
      });
    });

    return () => {
      cancelled = true;
    };
  }, [
    sidebarPinToken,
    pins,
    pinsQuery.isPending,
    pinsQuery.isFetching,
    activeMapId,
    activeMap,
    profileSlug,
    mapSlug,
    setSearchParams,
  ]);

  useEffect(() => {
    if (!quickAddPin) return;
    const { lat, lng } = quickAddPin;
    const map = mapRef.current;
    if (!map) return;
    const upd = () => {
      const p = map.lngLatToScreen(lng, lat);
      if (p) setQuickAddAnchorScreen(p);
    };
    upd();
    const raf = requestAnimationFrame(upd);
    const unsub = map.subscribeCamera(upd);
    window.addEventListener("resize", upd);
    return () => {
      cancelAnimationFrame(raf);
      unsub();
      window.removeEventListener("resize", upd);
    };
  }, [quickAddPin]);

  useEffect(() => {
    registerPanelPinFocusHandler(focusContentPanelPin);
    return () => registerPanelPinFocusHandler(null);
  }, [focusContentPanelPin, registerPanelPinFocusHandler]);

  useEffect(() => {
    registerAddPinFromPlaceHandler(async (place) => {
      if (!canEdit) return false;
      try {
        const pin = await createPinAndOpenQuickAdd(place.lng, place.lat, {
          searchPlace: place,
        });
        return pin != null;
      } catch (e) {
        toast.error(
          e instanceof Error ? e.message : "Could not create this pin.",
        );
        return false;
      }
    });
    return () => registerAddPinFromPlaceHandler(null);
  }, [canEdit, createPinAndOpenQuickAdd, registerAddPinFromPlaceHandler]);

  useEffect(() => {
    if (!sidebarPinToken) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        onClosePinMapPopover();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [sidebarPinToken, onClosePinMapPopover]);

  useEffect(() => {
    if (!pinCollisionPicker) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        onClosePinCollisionPicker();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [pinCollisionPicker, onClosePinCollisionPicker]);

  useEffect(() => {
    if (!activeRelocatePinId) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") setRelocatePinId(null);
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [activeRelocatePinId]);

  async function saveTag() {
    if (!activeMapId || !newTagName.trim()) return;
    if (tagEditTarget) {
      const { error } = await supabase
        .from("tags")
        .update({
          name: newTagName.trim(),
          color: newTagColor,
          icon_emoji: newTagEmoji.trim() || null,
          updated_at: new Date().toISOString(),
        })
        .eq("id", tagEditTarget.id);
      if (error) {
        toast.error(error.message);
        return;
      }
      toast.success("Tag updated");
      setTagDialogOpen(false);
      setTagEditTarget(null);
      await qc.invalidateQueries({ queryKey: ["tags", activeMapId] });
      await qc.invalidateQueries({ queryKey: ["pins", activeMapId] });
      return;
    }
    const { error } = await supabase.from("tags").insert({
      map_id: activeMapId,
      name: newTagName.trim(),
      color: newTagColor,
      icon_emoji: newTagEmoji.trim() || null,
    });
    if (error) {
      toast.error(error.message);
      return;
    }
    toast.success("Tag created");
    setNewTagName("");
    setTagDialogOpen(false);
    await qc.invalidateQueries({ queryKey: ["tags", activeMapId] });
  }

  const bottomSheetPin = bottomSheetPinId
    ? (pins.find((pin) => pin.id === bottomSheetPinId) ?? null)
    : null;
  const bottomSheetTitle = pinDetailSideSheetTitle(bottomSheetPin);

  if (mapLoading) {
    return <MapViewInitialLoader />;
  }

  if (routeMapStatus === "unavailable") {
    return <MapSlugAccessBlocked />;
  }

  if (!activeMapId) {
    return <MapViewInitialLoader label="No map available." busy={false} />;
  }

  return (
    <MapPageRoot>
      <MapLayer
        panelRightWidth={mapPanelRightWidth}
        timeline={timelineAvailable || showTimeline ? timelinePhase : undefined}
      >
        <MapVignette />
        <MapHost>
          <PinMap
            ref={mapRef}
            pins={pins}
            photoUrlByPinId={photoUrlByPinId}
            selectedTagIds={filterTagIds}
            selectedPinId={mapSelectedPinId}
            scrollHoverPinId={
              (showContentSidePanel || showTimeline) && !showSidePanel
                ? hoverPinId
                : null
            }
            suspendBlogScrollPanRef={suspendContentPanRef}
            collisionFocus={
              pinCollisionPicker
                ? {
                    pinIds: pinCollisionPicker.pinIds,
                    clickedPinId: pinCollisionPicker.clickedPinId,
                  }
                : null
            }
            contextDraftPin={
              pointerContextMenu?.type === "map"
                ? {
                    lng: pointerContextMenu.lng,
                    lat: pointerContextMenu.lat,
                  }
                : null
            }
            mapStyle={pinMapStyle}
            mapStyleOptions={pinMapStyleOptions}
            showPinRoute={showPinRoute}
            placeHighlight={globalSearchPlaceHighlight}
            exploreLayer={exploreLayer}
            onExploreEntryClick={onExploreEntryClick}
            onSelectPin={onSelectMapPin}
            onPinCollisionClick={onPinCollisionClick}
            initialCamera={resolvedInitialCamera}
            initialBbox={bboxFromUrl}
            cameraSyncKey={cameraSyncKey}
            onCameraIdle={onCameraIdle}
            onMapBackgroundClick={() => {
              if (pinCollisionPicker) {
                onClosePinCollisionPicker();
                return;
              }
              if (panelPinId && !isWideEnough) {
                bottomSheetDismissRef.current?.();
                return;
              }
              if (quickSettingsOpen && isWideEnough) {
                closeQuickSettings();
                return;
              }
              if (panelPinId) onClosePinMapPopover();
            }}
            onMapContextMenu={onMapContextMenu}
            onPinContextMenu={onPinContextMenu}
            relocatePinId={canEdit ? activeRelocatePinId : null}
            onRelocateClick={(pinId, lng, lat) => {
              void onRelocatePinAt(pinId, lng, lat);
            }}
          />
        </MapHost>
        <MapPageControls
          mapRef={mapRef}
          onFitPins={onFitPins}
          showOwnerCard={showOwnerCard}
          ownerCardHidden={showContentSidePanel}
          ownerProfile={ownerProfile}
          activeRelocatePinId={activeRelocatePinId}
          tags={tags}
          filterTagIds={filterTagIds}
          setFilterTagIds={setFilterTagIds}
          onNewTag={openNewTagDialog}
          onEditTag={openEditTagDialog}
          canEdit={canEdit}
          isOwner={isOwner}
          publicView={publicView}
          quickSettingsOpen={quickSettingsOpen}
          onQuickSettingsClick={() => {
            if (quickSettingsOpen) closeQuickSettings();
            else openQuickSettings();
          }}
          exploreExpanded={exploreExpanded}
          exploreActiveCategories={exploreActiveCategories}
          exploreFocusedCategoryId={exploreFocusedCategoryId}
          onToggleExploreExpanded={toggleExploreExpanded}
          exploreViewport={exploreViewportQuery}
          exploreEntries={exploreMapEntries}
          exploreResultsFetching={exploreResultsFetching}
          onGenerateExploreRoutes={onGenerateExploreRoutes}
          onSelectExploreEntry={onSelectExploreEntry}
          onToggleExploreCategory={toggleExploreCategory}
          onSelectExploreCategory={selectExploreCategory}
        />
        {timelineAvailable ? (
          <Suspense fallback={null}>
            <MapTimelineHandle
              expanded={timelineExpanded}
              onExpandedChange={onTimelineExpandedChange}
            />
          </Suspense>
        ) : null}
        {showContentSidePanel &&
        connectorPin &&
        typeof connectorPin.lat === "number" &&
        typeof connectorPin.lng === "number" ? (
          <MapPanelPinConnectorOverlay
            show
            pinLng={connectorPin.lng}
            pinLat={connectorPin.lat}
            color={pinRouteColor(pinSequenceTagColor(connectorPin))}
            getAnchor={getConnectorAnchor}
            scrollRootRef={contentScrollRef}
            sidePanelRef={contentSidePanelRef}
            mapRef={mapRef}
          />
        ) : null}
        {isWideEnough && contentPanelView ? (
          <MapBlogSidePanel
            ref={contentSidePanelRef}
            show={showContentSidePanel}
            onClosed={onContentPanelClosed}
          >
            {contentPanelView === "gallery" ? (
              <MapGalleryPanel
                mapSlug={mapSlug}
                embedded
                onViewPin={onSelectPin}
                scrollRootRef={contentScrollRef}
                onPinHover={handlePanelPinHover}
                onPinHoverEnd={handlePanelPinHoverEnd}
                activePinId={panelActivePinId}
                gridColumns={3}
              />
            ) : (
              <MapBlogPanel
                mapSlug={mapSlug}
                embedded
                onViewPin={onSelectPin}
                scrollRootRef={contentScrollRef}
                onPinHover={handlePanelPinHover}
                onPinHoverEnd={handlePanelPinHoverEnd}
                activePinId={panelActivePinId}
              />
            )}
            <MapBlogSidePanelScrim
              show={showSidePanel || showQuickSettingsPanel}
              onDismiss={
                showQuickSettingsPanel
                  ? closeQuickSettings
                  : onClosePinMapPopover
              }
            />
          </MapBlogSidePanel>
        ) : null}
        {showSidePanel && sidebarPinId ? (
          <MapSidePanel
            ref={sidePanelRef}
            animateIn={showSidePanel && sidePanelAnimateIn}
          >
            <PinDetailSideSheet
              key={sidebarPinId}
              pinId={sidebarPinId!}
              mapId={activeMapId!}
              mapRoute={activeMapRoute}
              mapPins={pins}
              onNavigatePin={onSelectPin}
              onClose={onClosePinMapPopover}
            />
          </MapSidePanel>
        ) : null}
        {exploreSelectedEntry && isWideEnough ? (
          <MapSidePanel ref={exploreSidePanelRef} animateIn>
            <ExploreDetailSideSheet
              entry={exploreSelectedEntry}
              mapId={activeMapId!}
              canEdit={canEdit}
              onClose={() => setExploreSelectedEntry(null)}
              onPinSaved={onSelectPin}
            />
          </MapSidePanel>
        ) : null}
        {showQuickSettingsPanel && activeMap && activeMapRoute ? (
          <MapSidePanel ref={quickSettingsPanelRef} animateIn containBody>
            <MapQuickSettingsSideSheet
              key={activeMap.id}
              map={activeMap}
              mapRoute={activeMapRoute}
              onClose={closeQuickSettings}
              onBasemapDraftChange={setQuickSettingsBasemapDraft}
            />
          </MapSidePanel>
        ) : null}
      </MapLayer>

      {showTimeline ? (
        <Suspense fallback={null}>
          <MapTimelineDock phase={timelinePhase}>
            <Suspense fallback={null}>
              <MapTimelinePanel
                key={activeMapId}
                pins={visiblePinsForFit}
                hasPins={pins.length > 0}
                loading={pinsQuery.isPending}
                photoUrlByPinId={photoUrlByPinId}
                activePinId={mapSelectedPinId ?? null}
                onSelectPin={onSelectPin}
                onPinHover={onPinHover}
                onPinHoverEnd={onPinHoverEnd}
              />
            </Suspense>
          </MapTimelineDock>
        </Suspense>
      ) : null}

      {!isWideEnough &&
      activeMap &&
      activeMapRoute &&
      isOwner &&
      !publicView ? (
        <MapQuickSettingsBottomSheet
          map={activeMap}
          mapRoute={activeMapRoute}
          open={quickSettingsOpen}
          onOpenChange={(open) => {
            if (open) openQuickSettings();
            else closeQuickSettings();
          }}
          onBasemapDraftChange={setQuickSettingsBasemapDraft}
        />
      ) : null}

      {!isWideEnough && exploreSelectedEntry ? (
        <BottomSheet
          open
          title={exploreSelectedEntry.title}
          overlay="none"
          modal={false}
          snapPoints={MAP_SHEET_SNAP_POINTS}
          onOpenChange={(open) => {
            if (!open) setExploreSelectedEntry(null);
          }}
        >
          <ExploreDetailSideSheet
            entry={exploreSelectedEntry}
            mapId={activeMapId!}
            canEdit={canEdit}
            onClose={() => setExploreSelectedEntry(null)}
            onPinSaved={onSelectPin}
          />
        </BottomSheet>
      ) : null}

      {!isWideEnough ? (
        <BottomSheet
          open={bottomSheetOpen && !stackCoversMap}
          popupRef={panelPopupRef}
          dismissRef={bottomSheetDismissRef}
          title={bottomSheetTitle}
          overlay="none"
          modal={false}
          snapPoints={MAP_SHEET_SNAP_POINTS}
          syncHistoryBack={!stackCoversMap}
          onDismissStart={() => {
            if (!stackCoversMap) beginPanelDismiss();
          }}
          onOpenChange={(open) => {
            if (!open) {
              setBottomSheetOpen(false);
              onClosePinMapPopover();
            }
          }}
        >
          {bottomSheetPinId ? (
            <PinDetailSideSheet
              key={bottomSheetPinId}
              pinId={bottomSheetPinId}
              mapId={activeMapId!}
              mapRoute={activeMapRoute}
              mapPins={pins}
              onNavigatePin={onSelectPin}
              onClose={onClosePinMapPopover}
              bottomSheet
            />
          ) : null}
        </BottomSheet>
      ) : null}

      {pinCollisionPicker ? (
        <PinMapCollisionPicker
          state={pinCollisionPicker}
          pins={pins}
          photoUrlByPinId={photoUrlByPinId}
          mapRef={mapRef}
          onSelectPin={onPickCollisionPin}
          onClose={onClosePinCollisionPicker}
          popupRef={collisionPopupRef}
          onDismissStart={onCollisionDismissStart}
        />
      ) : null}

      <MapPointerContextMenu
        target={pointerContextMenu}
        onTargetChange={setPointerContextMenu}
        canEdit={canEdit}
        tags={tags}
        pinTagIdsFor={pinTagIdsFor}
        onTogglePinTag={onTogglePinTag}
        onAddPinAt={onPlacementClick}
        onOpenPin={onSelectPin}
        onEditPin={(pinId) => {
          const row = pins.find((p) => p.id === pinId);
          if (!row) return;
          if (isMobile && activeMapRoute && row.slug.trim()) {
            navigate(pinEditHref(activeMapRoute, row.slug));
            return;
          }
          setFullEditPin(row);
        }}
        onMoveMarker={(pinId) => {
          setRelocatePinId(pinId);
        }}
        onRemovePin={onRemovePinFromMap}
      />

      <PinMapQuickAddDialog
        open={Boolean(canEdit && quickAddPin)}
        onOpenChange={(nextOpen) => {
          if (!nextOpen) {
            setQuickAddPin(null);
            setQuickAddAnchorScreen(null);
          }
        }}
        mapId={activeMapId}
        pin={canEdit ? quickAddPin : null}
        anchorScreen={canEdit && quickAddPin ? quickAddAnchorScreen : null}
        onEdit={(t) => {
          setQuickAddPin(null);
          setQuickAddAnchorScreen(null);
          if (isMobile && activeMapRoute && t.slug.trim()) {
            navigate(pinEditHref(activeMapRoute, t.slug));
            return;
          }
          setFullEditPin(t);
        }}
        onOpen={(t) => onSelectPin(t.id)}
      />
      {canEdit && fullEditPin && !isMobile ? (
        <Suspense fallback={null}>
          <PinFormDialog
            open
            onOpenChange={(open) => {
              if (!open) setFullEditPin(null);
            }}
            mapId={activeMapId}
            pin={fullEditPin}
          />
        </Suspense>
      ) : null}
      <Dialog
        open={tagDialogOpen}
        onOpenChange={(open) => {
          setTagDialogOpen(open);
          if (!open) setTagEditTarget(null);
        }}
      >
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{tagEditTarget ? "Edit tag" : "New tag"}</DialogTitle>
          </DialogHeader>
          <DialogBody>
            <DialogFormStack>
              <TagEntityLabelInput
                id="tag-name"
                label="Tag"
                name={newTagName}
                onNameChange={setNewTagName}
                placeholder="Tag name"
                color={newTagColor}
                onColorChange={setNewTagColor}
                emoji={newTagEmoji}
                onEmojiChange={setNewTagEmoji}
                emojiClearable
              />
            </DialogFormStack>
          </DialogBody>
          <DialogFooter>
            <Button
              variant="outline"
              onClick={() => {
                setTagDialogOpen(false);
                setTagEditTarget(null);
              }}
            >
              Cancel
            </Button>
            <Button onClick={() => void saveTag()}>
              {tagEditTarget ? "Save tag" : "Create tag"}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </MapPageRoot>
  );
}
