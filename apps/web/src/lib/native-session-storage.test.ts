import { describe, expect, it, vi } from "vitest";
import {
  nativeSessionStorage,
  sessionAuthOptions,
  sessionStorageKey,
} from "./native-session-storage";

function setup(stored?: string) {
  const plugin = {
    get: vi.fn(async () => (stored === undefined ? {} : { value: stored })),
    set: vi.fn(async () => {}),
    remove: vi.fn(async () => {}),
  };
  const fallback = {
    getItem: vi.fn(() => "from the web view"),
    setItem: vi.fn(),
    removeItem: vi.fn(),
  };
  return {
    plugin,
    fallback,
    storage: nativeSessionStorage("sb-abc-auth-token", plugin, fallback),
  };
}

describe("nativeSessionStorage", () => {
  it("reads the session from native code", async () => {
    const { storage } = setup('{"access_token":"a"}');
    expect(await storage.getItem("sb-abc-auth-token")).toBe(
      '{"access_token":"a"}',
    );
  });

  it("reads a missing session as signed out", async () => {
    const { storage } = setup();
    expect(await storage.getItem("sb-abc-auth-token")).toBeNull();
  });

  it("hands a new session to native code and removes it on sign-out", async () => {
    const { storage, plugin, fallback } = setup();
    await storage.setItem("sb-abc-auth-token", "session");
    await storage.removeItem("sb-abc-auth-token");
    expect(plugin.set).toHaveBeenCalledWith({ value: "session" });
    expect(plugin.remove).toHaveBeenCalled();
    expect(fallback.setItem).not.toHaveBeenCalled();
  });

  it("keeps everything else in the web view", async () => {
    const { storage, plugin, fallback } = setup("session");
    expect(await storage.getItem("sb-abc-auth-token-code-verifier")).toBe(
      "from the web view",
    );
    await storage.setItem("sb-abc-auth-token-code-verifier", "v");
    expect(fallback.setItem).toHaveBeenCalledWith(
      "sb-abc-auth-token-code-verifier",
      "v",
    );
    expect(plugin.get).not.toHaveBeenCalled();
  });
});

describe("sessionAuthOptions", () => {
  it("leaves the browser as it was", () => {
    expect(sessionAuthOptions("https://abc.supabase.co", "web")).toEqual({
      autoRefreshToken: true,
    });
  });

  it("stops supabase-js from refreshing in the Android app", () => {
    const options = sessionAuthOptions("https://abc.supabase.co", "android");
    expect(options.autoRefreshToken).toBe(false);
    expect(options.storageKey).toBe("sb-abc-auth-token");
  });
});

describe("sessionStorageKey", () => {
  it("matches the key supabase-js uses by default", () => {
    expect(sessionStorageKey("https://abc.supabase.co")).toBe(
      "sb-abc-auth-token",
    );
  });
});
