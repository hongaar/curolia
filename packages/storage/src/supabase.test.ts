import type { SupabaseClient } from "@supabase/supabase-js";
import { describe, expect, it, vi } from "vitest";

import { imageStorage } from ".";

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
