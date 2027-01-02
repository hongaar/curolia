import { describe, expect, it } from "vitest";

import {
  bottomSheetCloseThreshold,
  bottomSheetContentDrag,
  bottomSheetSnapCssHeight,
  bottomSheetSnapHeightPx,
  resolveBottomSheetRelease,
} from "./bottom-sheet-drag";

describe("bottomSheetCloseThreshold", () => {
  it("scales with sheet height above a minimum", () => {
    expect(bottomSheetCloseThreshold(280)).toBe(120);
    expect(bottomSheetCloseThreshold(900)).toBe(378);
  });
});

describe("snap point heights", () => {
  it("uses a share of the viewport", () => {
    expect(bottomSheetSnapHeightPx({ fraction: 0.5 }, 800)).toBe(400);
    expect(bottomSheetSnapCssHeight({ fraction: 0.5 })).toBe("50dvh");
  });

  it("respects the pixel cap", () => {
    const point = { fraction: 0.85, maxPx: 576 };
    expect(bottomSheetSnapHeightPx(point, 800)).toBe(576);
    expect(bottomSheetSnapHeightPx(point, 400)).toBe(340);
    expect(bottomSheetSnapCssHeight(point)).toBe("min(85dvh, 576px)");
  });
});

describe("resolveBottomSheetRelease", () => {
  const snapHeightsPx = [300, 600, 900];
  const release = (startIndex: number, deltaY: number) =>
    resolveBottomSheetRelease({ snapHeightsPx, startIndex, deltaY });

  it("stays put after a small drag", () => {
    expect(release(0, -40)).toBe(0);
    expect(release(1, 40)).toBe(1);
  });

  it("moves one snap point after a short, deliberate drag", () => {
    expect(release(0, -60)).toBe(1);
    expect(release(1, -60)).toBe(2);
    expect(release(1, 60)).toBe(0);
    expect(release(2, 60)).toBe(1);
  });

  it("moves to the nearest snap point after a long drag", () => {
    expect(release(0, -580)).toBe(2);
    expect(release(2, 580)).toBe(0);
  });

  it("closes only when dragged well below the lowest snap point", () => {
    expect(release(0, 100)).toBe(0);
    expect(release(0, 130)).toBe("dismiss");
    expect(release(1, 430)).toBe("dismiss");
  });
});

describe("bottomSheetContentDrag", () => {
  it("gives a swipe down to the sheet while the content is at its top", () => {
    expect(bottomSheetContentDrag({ deltaX: 2, deltaY: 12, atTop: true })).toBe(
      "sheet",
    );
  });

  it("lets scrolled content scroll back first", () => {
    expect(
      bottomSheetContentDrag({ deltaX: 0, deltaY: 12, atTop: false }),
    ).toBe("content");
  });

  it("leaves a swipe up to the content", () => {
    expect(
      bottomSheetContentDrag({ deltaX: 0, deltaY: -12, atTop: true }),
    ).toBe("content");
  });

  it("leaves a sideways swipe to the content", () => {
    expect(bottomSheetContentDrag({ deltaX: 14, deltaY: 6, atTop: true })).toBe(
      "content",
    );
  });

  it("waits for the finger to move", () => {
    expect(bottomSheetContentDrag({ deltaX: 0, deltaY: 0, atTop: true })).toBe(
      "undecided",
    );
  });
});
