import { describe, expect, it } from "vitest";

import { masonryPositions } from "./masonry-layout";

const WIDTH = 300;
const LANDSCAPE = 400;
const PORTRAIT = 575;

function columnsOf(heights: number[], columnCount: number): number[] {
  return masonryPositions(heights, columnCount, WIDTH).map((p) => p.column);
}

describe("masonryPositions", () => {
  it("fills rows from left to right when cards are equally tall", () => {
    expect(columnsOf(Array(7).fill(LANDSCAPE), 3)).toEqual([
      0, 1, 2, 0, 1, 2, 0,
    ]);
  });

  it("keeps the next row in order after one portrait photo", () => {
    const heights = [LANDSCAPE, LANDSCAPE, PORTRAIT, LANDSCAPE];
    expect(columnsOf([...heights, ...heights], 4)).toEqual([
      0, 1, 2, 3, 0, 1, 2, 3,
    ]);
  });

  it("passes over a column that is much taller than the others", () => {
    expect(columnsOf([1000, LANDSCAPE, LANDSCAPE, LANDSCAPE], 3)).toEqual([
      0, 1, 2, 1,
    ]);
  });

  it("never starts a card far above one that comes before it", () => {
    const heights = Array.from(
      { length: 200 },
      (_, i) => 200 + ((i * 97) % 400),
    );
    for (const columnCount of [2, 3, 4, 5]) {
      let lowestTop = 0;
      for (const { top } of masonryPositions(heights, columnCount, WIDTH)) {
        expect(top).toBeGreaterThanOrEqual(lowestTop - WIDTH * 0.6);
        lowestTop = Math.max(lowestTop, top);
      }
    }
  });
});
