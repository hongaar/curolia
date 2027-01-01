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
  it("uses a lighter orange on dark maps", () => {
    expect(pinRoutePaint(true)["line-color"]).not.toBe(
      pinRoutePaint(false)["line-color"],
    );
  });

  it("is a valid map style", () => {
    expect(styleErrors(pinRoutePaint(false))).toEqual([]);
    expect(styleErrors(pinRoutePaint(true))).toEqual([]);
  });
});
