import { beforeEach, describe, expect, it, vi } from "vitest";

const native = vi.hoisted(() => ({
  platform: "android",
  isTestDevice: vi.fn(),
}));

vi.mock("@capacitor/core", () => ({
  Capacitor: { getPlatform: () => native.platform },
  registerPlugin: () => ({ isTestDevice: native.isTestDevice }),
}));

import { isTestDevice } from "./test-device";

describe("isTestDevice", () => {
  beforeEach(() => {
    native.platform = "android";
    native.isTestDevice.mockReset();
  });

  it("recognises Google's test devices", async () => {
    native.isTestDevice.mockResolvedValue({ value: true });
    expect(await isTestDevice()).toBe(true);
  });

  it("treats other Android devices as real", async () => {
    native.isTestDevice.mockResolvedValue({ value: false });
    expect(await isTestDevice()).toBe(false);
  });

  it("treats the device as real when the check fails", async () => {
    native.isTestDevice.mockRejectedValue(new Error("not implemented"));
    expect(await isTestDevice()).toBe(false);
  });

  it.each(["web", "ios"])("does not ask on %s", async (platform) => {
    native.platform = platform;
    expect(await isTestDevice()).toBe(false);
    expect(native.isTestDevice).not.toHaveBeenCalled();
  });
});
