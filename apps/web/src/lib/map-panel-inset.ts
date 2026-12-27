import { mapChromeInset } from "@/lib/map-anchor-floating-ui";
import type { BottomSheetSnapPoint } from "@curolia/ui/bottom-sheet";

/** Side panel vs bottom sheet — same map pan/restore behavior, different inset axis. */
export type MapPanelLayout = "side" | "bottom";

export const SIDE_PANEL_FALLBACK_WIDTH_PX = 384;

/** Desktop blog panel width (~2/3 viewport) when element is not yet measured. */
export const BLOG_PANEL_FALLBACK_WIDTH_PX =
  typeof window !== "undefined" ? Math.round(window.innerWidth * (2 / 3)) : 853;

/** Sheets about something on the map: a third of the screen, two thirds, full. */
export const MAP_SHEET_SNAP_POINTS: readonly BottomSheetSnapPoint[] = [
  { fraction: 1 / 3 },
  { fraction: 2 / 3 },
  { fraction: 1 },
];

/**
 * Map padding that centers a point between the top menu and a bottom sheet.
 * `null` when the sheet leaves no useful strip of map (fully open).
 */
export function bottomSheetMapInset(
  sheetHeightPx: number,
  viewportHeight = window.innerHeight,
): { top: number; bottom: number } | null {
  if (sheetHeightPx > viewportHeight * 0.75) return null;
  return { top: mapChromeInset().top, bottom: sheetHeightPx };
}

export function measureMapPanelInset(
  layout: MapPanelLayout,
  element: HTMLElement | null | undefined,
): { top?: number; right?: number; bottom?: number } {
  if (layout === "side") {
    return {
      right: element?.offsetWidth ?? SIDE_PANEL_FALLBACK_WIDTH_PX,
    };
  }
  const viewportHeight = window.innerHeight;
  const measured = element?.getBoundingClientRect().height ?? 0;
  return (
    (measured >= 48 ? bottomSheetMapInset(measured, viewportHeight) : null) ?? {
      top: mapChromeInset().top,
      bottom: viewportHeight / 3,
    }
  );
}
