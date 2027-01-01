/**
 * How much lower (as a share of the column width) a column may end than the
 * shortest one and still take the next card. A portrait and a landscape phone
 * photo differ by 4/3 - 3/4 = 0.583 of the width, so one portrait in a row does
 * not push the next row out of order.
 */
const SAME_ROW_TOLERANCE = 0.6;

export type MasonryPosition = { column: number; top: number };

/**
 * Places cards so that they read from left to right, then top to bottom, as
 * well as their different heights allow: each card goes to the leftmost column
 * that ends at about the same height as the shortest one. A card therefore
 * never starts more than the tolerance above a card that comes before it.
 *
 * The Android app has the same rule in `Masonry.kt`; change both together.
 */
export function masonryPositions(
  /** Height of each card in reading order, with the gap below it. */
  heights: readonly number[],
  columnCount: number,
  columnWidth: number,
): MasonryPosition[] {
  const columnEnds = new Array<number>(Math.max(1, columnCount)).fill(0);
  const tolerance = columnWidth * SAME_ROW_TOLERANCE;

  return heights.map((height) => {
    const limit = Math.min(...columnEnds) + tolerance;
    const column = columnEnds.findIndex((end) => end <= limit);
    const top = columnEnds[column]!;
    columnEnds[column] = top + height;
    return { column, top };
  });
}
