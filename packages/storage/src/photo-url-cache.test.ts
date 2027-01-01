import type { SupabaseClient } from "@supabase/supabase-js";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { clearPhotoUrlCache, imageStorage, PHOTO_URL_TTL_SECONDS } from ".";

const STORAGE_KEY = "curolia:pin-photo-urls:v1";

function fakeClient() {
  let counter = 0;
  const createSignedUrls = vi.fn(async (...[paths]: [string[], number]) => {
    counter += 1;
    return {
      data: paths.map((path) => ({
        path,
        signedUrl: `https://cdn.test/${path}?token=t${counter}`,
        error: null,
      })),
      error: null,
    };
  });
  const client = {
    storage: { from: () => ({ createSignedUrls }) },
  } as unknown as SupabaseClient;
  return { client, createSignedUrls };
}

function memoryStorage(): Storage {
  const data = new Map<string, string>();
  return {
    get length() {
      return data.size;
    },
    clear: () => data.clear(),
    getItem: (key) => data.get(key) ?? null,
    key: (index) => [...data.keys()][index] ?? null,
    removeItem: (key) => void data.delete(key),
    setItem: (key, value) => void data.set(key, String(value)),
  };
}

describe("photoUrls", () => {
  beforeEach(() => {
    vi.stubGlobal("localStorage", memoryStorage());
    clearPhotoUrlCache();
    vi.useFakeTimers();
    vi.setSystemTime(new Date("2026-11-27T12:00:00Z"));
  });
  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  it("signs with a long TTL and reuses the same URL on later calls", async () => {
    const { client, createSignedUrls } = fakeClient();

    const first = await imageStorage(client).photoUrls(["a.jpg", "b.jpg"]);
    const second = await imageStorage(client).photoUrls(["a.jpg", "b.jpg"]);

    expect(second).toEqual(first);
    expect(createSignedUrls).toHaveBeenCalledTimes(1);
    expect(createSignedUrls).toHaveBeenCalledWith(
      ["a.jpg", "b.jpg"],
      PHOTO_URL_TTL_SECONDS,
    );
  });

  it("only signs paths that are not cached yet", async () => {
    const { client, createSignedUrls } = fakeClient();

    await imageStorage(client).photoUrls(["a.jpg"]);
    await imageStorage(client).photoUrls(["a.jpg", "b.jpg"]);

    expect(createSignedUrls).toHaveBeenLastCalledWith(
      ["b.jpg"],
      PHOTO_URL_TTL_SECONDS,
    );
  });

  it("shares in-flight signing between concurrent callers", async () => {
    const { client, createSignedUrls } = fakeClient();

    const [one, two] = await Promise.all([
      imageStorage(client).photoUrls(["a.jpg"]),
      imageStorage(client).photoUrls(["a.jpg"]),
    ]);

    expect(one).toEqual(two);
    expect(createSignedUrls).toHaveBeenCalledTimes(1);
  });

  it("reuses URLs persisted by a previous page load", async () => {
    const { client } = fakeClient();
    const first = await imageStorage(client).photoUrls(["a.jpg"]);
    expect(localStorage.getItem(STORAGE_KEY)).toContain("a.jpg");

    // Simulate a reload: drop in-memory state but keep localStorage.
    const persisted = localStorage.getItem(STORAGE_KEY)!;
    clearPhotoUrlCache();
    localStorage.setItem(STORAGE_KEY, persisted);
    vi.resetModules();
    const fresh = await import(".");
    const reloaded = fakeClient();

    const second = await fresh
      .imageStorage(reloaded.client)
      .photoUrls(["a.jpg"]);
    expect(second).toEqual(first);
    expect(reloaded.createSignedUrls).not.toHaveBeenCalled();
  });

  it("re-signs once a URL is within a day of expiring", async () => {
    const { client, createSignedUrls } = fakeClient();
    const first = await imageStorage(client).photoUrls(["a.jpg"]);

    vi.advanceTimersByTime((PHOTO_URL_TTL_SECONDS - 23 * 3600) * 1000);
    const second = await imageStorage(client).photoUrls(["a.jpg"]);

    expect(second["a.jpg"]).not.toEqual(first["a.jpg"]);
    expect(createSignedUrls).toHaveBeenCalledTimes(2);
  });

  it("clears persisted URLs", async () => {
    const { client, createSignedUrls } = fakeClient();
    await imageStorage(client).photoUrls(["a.jpg"]);

    clearPhotoUrlCache();
    expect(localStorage.getItem(STORAGE_KEY)).toBeNull();
    await imageStorage(client).photoUrls(["a.jpg"]);
    expect(createSignedUrls).toHaveBeenCalledTimes(2);
  });

  it("omits paths that fail to sign", async () => {
    const createSignedUrls = vi.fn(async (paths: string[]) => ({
      data: paths.map((path) => ({
        path,
        signedUrl: path === "ok.jpg" ? "https://cdn.test/ok" : "",
        error: path === "ok.jpg" ? null : "not found",
      })),
      error: null,
    }));
    const client = {
      storage: { from: () => ({ createSignedUrls }) },
    } as unknown as SupabaseClient;
    const spy = vi.spyOn(console, "error").mockImplementation(() => {});

    expect(
      await imageStorage(client).photoUrls(["ok.jpg", "gone.jpg"]),
    ).toEqual({
      "ok.jpg": "https://cdn.test/ok",
    });
    spy.mockRestore();
  });
});
