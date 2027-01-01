import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

async function loadFlags(search = "") {
  vi.resetModules();
  window.history.replaceState(null, "", `/${search}`);
  return (await import("./feature-flags")).featureFlags;
}

describe("featureFlags", () => {
  beforeEach(() => {
    localStorage.clear();
    vi.stubEnv("VITE_FEATURE_HOME_RECENTLY_VISITED", "");
    vi.stubEnv("VITE_FEATURE_SIDE_SHEET_PHOTO_GRID", "");
    vi.stubEnv("VITE_FEATURE_BOTTOM_SHEET_PHOTO_GRID", "");
  });

  afterEach(() => {
    vi.restoreAllMocks();
    vi.unstubAllEnvs();
    localStorage.clear();
    window.history.replaceState(null, "", "/");
  });

  it("uses the defaults when nothing is set", async () => {
    const flags = await loadFlags();
    expect(flags.homeRecentlyVisited).toBe(false);
    expect(flags.sideSheetPhotoGrid).toBe(true);
  });

  it("lets build variables replace the defaults", async () => {
    vi.stubEnv("VITE_FEATURE_HOME_RECENTLY_VISITED", "true");
    vi.stubEnv("VITE_FEATURE_SIDE_SHEET_PHOTO_GRID", "0");
    const flags = await loadFlags();
    expect(flags.homeRecentlyVisited).toBe(true);
    expect(flags.sideSheetPhotoGrid).toBe(false);
  });

  it("remembers a choice from the URL over the build variable until reset", async () => {
    vi.stubEnv("VITE_FEATURE_SIDE_SHEET_PHOTO_GRID", "true");
    const off = await loadFlags("?feature=sideSheetPhotoGrid:off");
    expect(off.sideSheetPhotoGrid).toBe(false);
    expect((await loadFlags()).sideSheetPhotoGrid).toBe(false);

    const reset = await loadFlags("?feature=sideSheetPhotoGrid:reset");
    expect(reset.sideSheetPhotoGrid).toBe(true);
    expect((await loadFlags()).sideSheetPhotoGrid).toBe(true);
  });

  it("takes several choices and ignores unknown names and values", async () => {
    const flags = await loadFlags(
      "?feature=homeRecentlyVisited:on&feature=sideSheetPhotoGrid:maybe&feature=toString:on",
    );
    expect(flags).toEqual({
      homeRecentlyVisited: true,
      sideSheetPhotoGrid: true,
      bottomSheetPhotoGrid: true,
      timelineView: true,
      nativeMap: false,
      nativeLists: false,
      nativePin: false,
      nativePinEdit: false,
      nativeSignIn: false,
      nativeSettings: false,
      nativeProfile: false,
      nativeMapSettings: false,
      nativeInvitations: false,
      nativeWhatsNew: false,
      nativePlugins: false,
      nativePublicProfile: false,
      nativeSmallPages: false,
    });
    expect(localStorage.length).toBe(1);
  });

  it("falls back to the shared values when storage is blocked", async () => {
    vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => {
      throw new Error("blocked");
    });
    expect((await loadFlags()).sideSheetPhotoGrid).toBe(true);
  });
});
