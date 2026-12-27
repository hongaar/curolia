/** One resting height of the sheet, as a share of the viewport height. */
export type BottomSheetSnapPoint = {
  /** Share of the viewport height (0–1). */
  fraction: number;
  /** Upper bound in pixels, for sheets that should not grow on tall screens. */
  maxPx?: number;
};

/** A drag of at least this far always moves the sheet by one snap point. */
const SNAP_DRAG_PX = 56;

export function bottomSheetSnapCssHeight(point: BottomSheetSnapPoint): string {
  const viewportHeight = `${point.fraction * 100}dvh`;
  return point.maxPx === undefined
    ? viewportHeight
    : `min(${viewportHeight}, ${point.maxPx}px)`;
}

export function bottomSheetSnapHeightPx(
  point: BottomSheetSnapPoint,
  viewportHeight: number,
): number {
  return Math.min(
    viewportHeight * point.fraction,
    point.maxPx ?? Number.POSITIVE_INFINITY,
  );
}

/** How far below its lowest snap point the sheet must be dragged to close. */
export function bottomSheetCloseThreshold(lowestHeightPx: number): number {
  return Math.max(120, lowestHeightPx * 0.42);
}

/**
 * Where the sheet goes when a drag ends: the index of a snap point, or
 * `"dismiss"`. `snapHeightsPx` is ordered from lowest to highest.
 */
export function resolveBottomSheetRelease({
  snapHeightsPx,
  startIndex,
  deltaY,
}: {
  snapHeightsPx: readonly number[];
  startIndex: number;
  /** Pointer travel since the drag started; positive is down. */
  deltaY: number;
}): number | "dismiss" {
  const lowest = snapHeightsPx[0]!;
  const releasedHeight = snapHeightsPx[startIndex]! - deltaY;
  if (lowest - releasedHeight >= bottomSheetCloseThreshold(lowest)) {
    return "dismiss";
  }

  let nearest = 0;
  snapHeightsPx.forEach((height, index) => {
    if (
      Math.abs(height - releasedHeight) <
      Math.abs(snapHeightsPx[nearest]! - releasedHeight)
    ) {
      nearest = index;
    }
  });
  if (nearest !== startIndex || Math.abs(deltaY) < SNAP_DRAG_PX) return nearest;
  const next = startIndex + (deltaY < 0 ? 1 : -1);
  return Math.max(0, Math.min(snapHeightsPx.length - 1, next));
}
