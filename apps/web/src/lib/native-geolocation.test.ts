import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  ensureNativeLocationPermission,
  initialLocateButtonKind,
  loadLocateButtonKind,
  locationButtonErrorMessage,
} from "./native-geolocation";

const native = vi.hoisted(() => ({
  platform: "android",
  checkPermissions: vi.fn(),
  requestPermissions: vi.fn(),
  getLocationButtonState: vi.fn(),
}));

vi.mock("@capacitor/core", () => ({
  Capacitor: {
    getPlatform: () => native.platform,
    isNativePlatform: () => native.platform !== "web",
  },
}));
vi.mock("@capacitor/geolocation", () => ({ Geolocation: native }));

beforeEach(() => {
  vi.resetAllMocks();
  native.platform = "android";
});

describe("locate button kind", () => {
  it("is our own button on the web and iOS", () => {
    native.platform = "web";
    expect(initialLocateButtonKind()).toBe("own");
    native.platform = "ios";
    expect(initialLocateButtonKind()).toBe("own");
  });

  it("depends on the device on Android", async () => {
    expect(initialLocateButtonKind()).toBeNull();
    native.getLocationButtonState.mockResolvedValue({ state: "system" });
    expect(await loadLocateButtonKind()).toBe("system");
    native.getLocationButtonState.mockResolvedValue({ state: "compat" });
    expect(await loadLocateButtonKind()).toBe("own");
  });

  it("falls back to our own button when Android can't tell", async () => {
    native.getLocationButtonState.mockRejectedValue(new Error("missing"));
    expect(await loadLocateButtonKind()).toBe("own");
  });
});

describe("ensureNativeLocationPermission", () => {
  it.each([
    ["denied", "granted", true],
    ["granted", "granted", true],
    ["denied", "denied", false],
  ])("precise %s, approximate %s: %s", async (location, coarse, expected) => {
    native.checkPermissions.mockResolvedValue({ location: "prompt" });
    native.requestPermissions.mockResolvedValue({
      location,
      coarseLocation: coarse,
    });
    expect(await ensureNativeLocationPermission()).toBe(expected);
  });
});

it("never shows an unknown error's own words", () => {
  expect(locationButtonErrorMessage("OS-PLUG-GLOC-0010")).toBe(
    "Location request timed out.",
  );
  expect(locationButtonErrorMessage(undefined)).toBe(
    "Could not get your location.",
  );
});
