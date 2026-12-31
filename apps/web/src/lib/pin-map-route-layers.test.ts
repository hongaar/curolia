import { validateStyleMin } from "@maplibre/maplibre-gl-style-spec";
import { describe, expect, it } from "vitest";

import { pinRoutePaint } from "./pin-map-route-layers";

function styleErrors(paint: ReturnType<typeof pinRoutePaint>) {
  return validateStyleMin({
    version: 8,
    sources: {
      route: {
        type: "geojson",
        data: { type: "FeatureCollection", features: [] },
      },
    },
    layers: [{ id: "route", type: "line", source: "route", paint }],
  });
}

describe("pinRoutePaint", () => {
  it("draws the same orange dots with and without an open pin", () => {
    const paint = pinRoutePaint(null, false);
    const active = pinRoutePaint("pin-1", false);
    expect(active["line-color"]).toBe(paint["line-color"]);
    expect(active["line-dasharray"]).toEqual(paint["line-dasharray"]);
    expect(active["line-width"]).not.toEqual(paint["line-width"]);
  });

  it("uses a lighter orange on dark maps", () => {
    expect(pinRoutePaint(null, true)["line-color"]).not.toBe(
      pinRoutePaint(null, false)["line-color"],
    );
  });

  it("is a valid map style", () => {
    expect(styleErrors(pinRoutePaint(null, false))).toEqual([]);
    expect(styleErrors(pinRoutePaint("pin-1", true))).toEqual([]);
  });
});
