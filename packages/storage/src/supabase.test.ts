import type { SupabaseClient } from "@supabase/supabase-js";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { clearPhotoUrlCache, imageStorage, PHOTO_URL_TTL_SECONDS } from ".";

function storageWith(methods: Record<string, unknown>) {
  const from = vi.fn(() => methods);
  const client = { storage: { from } } as unknown as SupabaseClient;
  return { storage: imageStorage(client), from };
}

describe("supabase image storage", () => {
  it("keeps an existing file unless asked to replace it", async () => {
    const upload = vi.fn(async () => ({ error: null }));
    const { storage, from } = storageWith({ upload });
    const file = new Blob(["x"], { type: "image/png" });

    await storage.upload("pin-photos", "m/p/a.png", file);
    await storage.upload("avatars", "u/avatar.png", file, { replace: true });

    expect(from.mock.calls).toEqual([["pin-photos"], ["avatars"]]);
    expect(upload).toHaveBeenNthCalledWith(1, "m/p/a.png", file, {
      upsert: false,
      contentType: "image/png",
    });
    expect(upload).toHaveBeenNthCalledWith(2, "u/avatar.png", file, {
      upsert: true,
      contentType: "image/png",
    });
  });

  it("throws what the provider refuses", async () => {
    const error = new Error("denied");
    const refuse = async () => ({ data: null, error });
    const { storage } = storageWith({
      upload: refuse,
      download: refuse,
      remove: refuse,
      list: refuse,
      createSignedUrls: refuse,
    });

    await expect(storage.upload("avatars", "a", new Blob())).rejects.toBe(
      error,
    );
    await expect(storage.download("avatars", "a")).rejects.toBe(error);
    await expect(storage.remove("avatars", ["a"])).rejects.toBe(error);
    await expect(storage.removeFolder("avatars", "u")).rejects.toBe(error);
    await expect(storage.temporaryPhotoUrls(["a"], 60)).rejects.toBe(error);
  });

  it("removes the files of a folder and asks nothing for an empty one", async () => {
    const remove = vi.fn(async () => ({ error: null }));
    const list = vi
      .fn()
      .mockResolvedValueOnce({ data: [{ name: "a.jpg" }], error: null })
      .mockResolvedValueOnce({ data: [], error: null });
    const { storage } = storageWith({ list, remove });

    await storage.removeFolder("map-covers", "m1");
    await storage.removeFolder("map-covers", "m2");

    expect(remove.mock.calls).toEqual([[["m1/a.jpg"]]]);
  });
});

describe("resized images", () => {
  const SITE = "https://p.supabase.co/storage/v1/object";

  function resizingStorage(
    createSignedUrl = vi.fn(async (path: string, ..._rest: unknown[]) => ({
      data: { signedUrl: `${SITE}/../render/${path}` } as {
        signedUrl: string;
      } | null,
      error: null as Error | null,
    })),
  ) {
    const from = (bucket: string) => ({
      createSignedUrl,
      getPublicUrl: (path: string) => ({
        data: { publicUrl: `${SITE}/public/${bucket}/${path}` },
      }),
    });
    const client = { storage: { from } } as unknown as SupabaseClient;
    return { storage: imageStorage(client, "supabase"), createSignedUrl };
  }

  beforeEach(() => clearPhotoUrlCache());

  it("leaves every address alone when it is off", () => {
    const { storage } = storageWith({});
    const url = `${SITE}/public/avatars/u/a.jpg`;
    expect(storage.resizedUrl(url, "small")).toBe(url);
  });

  it("gives a public image in a size at once, with its version", () => {
    const { storage } = resizingStorage();
    expect(
      storage.resizedUrl(`${SITE}/public/map-covers/m/cover.jpg?v=5`, "medium"),
    ).toBe(
      "https://p.supabase.co/storage/v1/render/image/public/map-covers/m/cover.jpg?v=5&width=960&height=960&resize=contain",
    );
  });

  it("leaves originals, moving pictures and other sites alone", () => {
    const { storage } = resizingStorage();
    for (const [url, size] of [
      [`${SITE}/sign/pin-photos/m/p/a.jpg?token=1`, "original"],
      [`${SITE}/public/changelog/a.gif`, "small"],
      [`${SITE}/sign/other/a.jpg?token=1`, "small"],
      ["https://live.staticflickr.com/a.jpg", "small"],
      ["blob:https://curolia.com/1", "small"],
      ["", "small"],
    ] as const) {
      expect(storage.resizedUrl(url, size)).toBe(url);
    }
  });

  it("signs a private photo once per size, when it is asked for", async () => {
    const { storage, createSignedUrl } = resizingStorage();
    const url = `${SITE}/sign/pin-photos/m/p/a%20b.jpg?token=1`;

    const small = storage.resizedUrl(url, "small");
    expect(createSignedUrl).not.toHaveBeenCalled();
    if (typeof small === "string") throw new Error("expected a function");
    const [one, two] = await Promise.all([small(), small()]);

    expect(one).toBe(two);
    expect(createSignedUrl).toHaveBeenCalledTimes(1);
    expect(createSignedUrl).toHaveBeenCalledWith(
      "m/p/a b.jpg",
      PHOTO_URL_TTL_SECONDS,
      { transform: { width: 320, height: 320, resize: "contain" } },
    );
    // Known now, so the next screen shows it without waiting.
    expect(storage.resizedUrl(url, "small")).toBe(one);
    expect(typeof storage.resizedUrl(url, "large")).toBe("function");
  });

  it("falls back to the original when signing fails", async () => {
    const error = new Error("down");
    const { storage } = resizingStorage(
      vi.fn(async () => ({ data: null, error })),
    );
    const spy = vi.spyOn(console, "error").mockImplementation(() => {});
    const url = `${SITE}/sign/pin-photos/m/p/a.jpg?token=1`;
    const small = storage.resizedUrl(url, "small");
    expect(await (small as () => Promise<string>)()).toBe(url);
    spy.mockRestore();
  });

  it("signs a few photos at a time", async () => {
    let running = 0;
    let most = 0;
    const { storage, createSignedUrl } = resizingStorage(
      vi.fn(async (path: string) => {
        running += 1;
        most = Math.max(most, running);
        await new Promise((done) => setTimeout(done, 1));
        running -= 1;
        return { data: { signedUrl: path }, error: null };
      }),
    );
    await Promise.all(
      Array.from({ length: 20 }, (_, i) => {
        const url = `${SITE}/sign/pin-photos/m/p/${i}.jpg?token=1`;
        return (storage.resizedUrl(url, "small") as () => Promise<string>)();
      }),
    );
    expect(createSignedUrl).toHaveBeenCalledTimes(20);
    expect(most).toBe(6);
  });
});
