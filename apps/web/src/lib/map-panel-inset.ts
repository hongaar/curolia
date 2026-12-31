import {
  heightBelowMapLayer,
  mapChromeInset,
} from "@/lib/map-anchor-floating-ui";
import type { BottomSheetSnapPoint } from "@curolia/ui/bottom-sheet";

/** Side panel vs bottom sheet — same map pan/restore behavior, different inset axis. */
export type MapPanelLayout = "side" | "bottom";

export const SIDE_PANEL_FALLBACK_WIDTH_PX = 384;

/** Desktop blog panel width (~2/3 viewport) when element is not yet measured. */
export const BLOG_PANEL_FALLBACK_WIDTH_PX =
  typeof window !== "undefined" ? Math.round(window.innerWidth * (2 / 3)) : 853;

/** Sheets about something on the map: half the screen, then full. */
export const MAP_SHEET_SNAP_POINTS: readonly BottomSheetSnapPoint[] = [
  { fraction: 1 / 2 },
  { fraction: 1 },
];

export function measureMapPanelInset(
  layout: MapPanelLayout,
  element: HTMLElement | null | undefined,
): { top?: number; right?: number; bottom?: number } {
  if (layout === "side") {
    return {
      right: element?.offsetWidth ?? SIDE_PANEL_FALLBACK_WIDTH_PX,
    };
  }
  // A full-screen sheet hides the map, so aim for the half it returns to.
  const halfHeight = window.innerHeight / 2;
  const measured = element?.getBoundingClientRect().height ?? 0;
  return {
    top: mapChromeInset().top,
    bottom: Math.max(
      0,
      (measured >= 48 ? Math.min(measured, halfHeight) : halfHeight) -
        heightBelowMapLayer(),
    ),
  };
}
