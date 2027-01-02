import { describe, expect, it } from "vitest";
import { nativeMapOwner, nativeMapViews } from "./native-map-params";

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

describe("nativeMapOwner", () => {
  const owner = {
    displayName: "Anna",
    avatarUrl: null,
    gravatarHash: "abc",
    bio: null,
    profileSlug: "anna",
  };

  it("has nothing to show on one's own map", () => {
    expect(nativeMapOwner(null)).toBeNull();
  });

  it("falls back to Gravatar's picture and links to the profile", () => {
    const sent = JSON.parse(nativeMapOwner(owner) ?? "");
    expect(sent.name).toBe("Anna");
    expect(sent.avatar).toContain("gravatar.com/avatar/abc");
    expect(sent.path).toBe("/anna");
  });

  it("prefers the stored picture", () => {
    const avatarUrl = "https://example.com/anna.jpg";
    const sent = JSON.parse(nativeMapOwner({ ...owner, avatarUrl }) ?? "");
    expect(sent.avatar).toBe(avatarUrl);
  });
});
