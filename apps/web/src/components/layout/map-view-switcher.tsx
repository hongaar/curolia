import { mapViewSwitchHref, type MapViewPathSegment } from "@/lib/app-paths";
import { mapRouteForMap } from "@/lib/map-route";
import {
  isTimelineViewAvailable,
  MAP_VIEW_SEGMENTS,
  normalizeMapViewSettings,
} from "@/lib/map-view-settings";
import { isBaseRoute } from "@/lib/stack-routes";
import { useMap } from "@/providers/map-context";
import {
  SegmentedSwitcher,
  SegmentedSwitcherLink,
} from "@curolia/ui/segmented-switcher";
import {
  BookOpen,
  CalendarRange,
  LayoutGrid,
  Map as MapIcon,
} from "lucide-react";
import { useLocation } from "react-router-dom";

const VIEW_ICONS = {
  map: <MapIcon />,
  blog: <BookOpen />,
  gallery: <LayoutGrid />,
  timeline: <CalendarRange />,
} as const;

const VIEW_LABELS = {
  map: "Map",
  blog: "Blog",
  gallery: "Gallery",
  timeline: "Timeline",
} as const;

export function MapViewSwitcher({
  size = "lg",
  labelMode = "container",
}: {
  size?: "default" | "lg";
  labelMode?: "viewport" | "container";
} = {}) {
  const { pathname, search } = useLocation();
  const { activeMap } = useMap();

  if (
    !activeMap?.owner_profile_slug ||
    !activeMap.slug ||
    !isBaseRoute(pathname)
  ) {
    return null;
  }

  const settings = normalizeMapViewSettings(activeMap);
  const enabledViews: MapViewPathSegment[] = MAP_VIEW_SEGMENTS.filter(
    (view) => settings.enabled[view],
  );
  if (isTimelineViewAvailable(settings)) enabledViews.push("timeline");
  if (enabledViews.length <= 1) {
    return null;
  }

  const route = mapRouteForMap(activeMap);

  return (
    <SegmentedSwitcher aria-label="Map view" size={size} labelMode={labelMode}>
      {enabledViews.map((view) => (
        <SegmentedSwitcherLink
          key={view}
          to={mapViewSwitchHref(view, route, search)}
          end
          icon={VIEW_ICONS[view]}
        >
          {VIEW_LABELS[view]}
        </SegmentedSwitcherLink>
      ))}
    </SegmentedSwitcher>
  );
}
