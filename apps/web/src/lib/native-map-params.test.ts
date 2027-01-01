import { describe, expect, it } from "vitest";
import { nativeMapViews } from "./native-map-params";

describe("nativeMapViews", () => {
  it("lists every view for a map without a choice", () => {
    expect(
      nativeMapViews({ default_map_view: "map", enabled_map_views: null }),
    ).toBe("map,blog,gallery");
  });

  it("leaves out the views a map turned off", () => {
    expect(
      nativeMapViews({
        default_map_view: "gallery",
        enabled_map_views: { map: true, blog: false, gallery: true },
      }),
    ).toBe("map,gallery");
  });
});
