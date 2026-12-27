import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import {
  measureMapPanelInset,
  SIDE_PANEL_FALLBACK_WIDTH_PX,
} from "./map-panel-inset";

describe("measureMapPanelInset", () => {
  beforeEach(() => vi.stubGlobal("window", { innerHeight: 900 }));
  afterEach(() => vi.unstubAllGlobals());

  const sheet = (height: number) =>
    ({ getBoundingClientRect: () => ({ height }) }) as HTMLElement;

  it("reads side panel width with fallback", () => {
    const el = { offsetWidth: 320 } as HTMLElement;
    expect(measureMapPanelInset("side", el)).toEqual({ right: 320 });
    expect(measureMapPanelInset("side", null)).toEqual({
      right: SIDE_PANEL_FALLBACK_WIDTH_PX,
    });
  });

  it("reads bottom sheet height", () => {
    expect(measureMapPanelInset("bottom", sheet(400))).toEqual({
      top: 0,
      bottom: 400,
    });
  });

  it("assumes the opening height when the sheet is missing or full", () => {
    const opening = { top: 0, bottom: 450 };
    expect(measureMapPanelInset("bottom", null)).toEqual(opening);
    expect(measureMapPanelInset("bottom", sheet(900))).toEqual(opening);
  });
});
