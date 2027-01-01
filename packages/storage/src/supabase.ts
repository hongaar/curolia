import type { SupabaseClient } from "@supabase/supabase-js";

import { limitConcurrency } from "./limit-concurrency";
import { cachedPhotoUrls, cachedUrl, knownUrl } from "./photo-url-cache";
import type { ImageResizing, ImageSize, ImageStorage } from "./types";

const PHOTOS = "pin-photos";

/** Longest side in pixels. */
const SIDES = { small: 320, medium: 960, large: 2048 } as const;
/** Resized addresses are signed one by one, because Supabase has no request for many. */
const SIGN_AT_ONCE = 6;
/** Moving pictures and drawings would lose what they are. */
const KEEP_AS_UPLOADED = /\.(gif|svg)$/i;

/** Width and height together, or Supabase crops the side that is left out. */
function fit(size: Exclude<ImageSize, "original">) {
  return {
    width: SIDES[size],
    height: SIDES[size],
    resize: "contain",
  } as const;
}

function supabaseImageStorage(
  client: SupabaseClient,
  resizing: ImageResizing,
): ImageStorage {
  const limited = limitConcurrency(SIGN_AT_ONCE);

  const resizedUrl: ImageStorage["resizedUrl"] = (url, size) => {
    if (resizing === "off" || size === "original") return url;
    const address = storageAddress(client, url);
    if (!address || KEEP_AS_UPLOADED.test(address.pathname)) return url;

    if (address.access === "public") {
      const { width, height, resize } = fit(size);
      const resized = new URL(url);
      resized.pathname = resized.pathname.replace(
        "/object/public/",
        "/render/image/public/",
      );
      resized.searchParams.set("width", String(width));
      resized.searchParams.set("height", String(height));
      resized.searchParams.set("resize", resize);
      return resized.href;
    }

    const key = `${size}:${address.path}`;
    return (
      knownUrl(key) ??
      (async () => {
        const signed = await cachedUrl(key, (seconds) =>
          limited(async () => {
            const { data, error } = await client.storage
              .from(PHOTOS)
              .createSignedUrl(address.path, seconds, { transform: fit(size) });
            if (error) throw error;
            return data.signedUrl;
          }),
        );
        return signed ?? url;
      })
    );
  };

  async function temporaryPhotoUrls(paths: string[], seconds: number) {
    const urls: Record<string, string> = {};
    if (paths.length === 0) return urls;
    const { data, error } = await client.storage
      .from(PHOTOS)
      .createSignedUrls(paths, seconds);
    if (error) throw error;
    paths.forEach((path, i) => {
      const row = data[i];
      if (row?.signedUrl && !row.error) urls[path] = row.signedUrl;
      else if (row?.error) console.error(path, row.error);
    });
    return urls;
  }

  async function remove(bucket: string, paths: string[]) {
    if (paths.length === 0) return;
    const { error } = await client.storage.from(bucket).remove(paths);
    if (error) throw error;
  }

  return {
    photoUrls: (paths) => cachedPhotoUrls(paths, temporaryPhotoUrls),
    temporaryPhotoUrls,
    resizedUrl,
    publicUrl: (bucket, path) =>
      client.storage.from(bucket).getPublicUrl(path).data.publicUrl,
    async upload(bucket, path, file, { replace = false } = {}) {
      const { error } = await client.storage.from(bucket).upload(path, file, {
        upsert: replace,
        ...(file.type ? { contentType: file.type } : {}),
      });
      if (error) throw error;
    },
    async download(bucket, path) {
      const { data, error } = await client.storage.from(bucket).download(path);
      if (error) throw error;
      return data;
    },
    remove,
    async removeFolder(bucket, folder) {
      const { data, error } = await client.storage.from(bucket).list(folder);
      if (error) throw error;
      await remove(
        bucket,
        data.map((file) => `${folder}/${file.name}`),
      );
    },
  };
}

type StorageAddress = {
  access: "public" | "signed";
  pathname: string;
  /** Path in the bucket, for a signed photo. */
  path: string;
};

/** What an address points at, or null when it is not one of this storage's. */
function storageAddress(
  client: SupabaseClient,
  url: string,
): StorageAddress | null {
  // "https://project.supabase.co/storage/v1/object/"
  const objects = client.storage
    .from(PHOTOS)
    .getPublicUrl("")
    .data.publicUrl.replace(/public\/.*$/, "");
  if (!url.startsWith(objects)) return null;
  const { pathname } = new URL(url);
  const rest = url.slice(objects.length).split("?")[0]!;
  if (rest.startsWith("public/")) {
    return { access: "public", pathname, path: "" };
  }
  const signed = `sign/${PHOTOS}/`;
  if (!rest.startsWith(signed)) return null;
  const path = decodeURIComponent(rest.slice(signed.length));
  return { access: "signed", pathname, path };
}

const byClient = new WeakMap<object, ImageStorage>();

/**
 * The app's image storage, for whoever this Supabase client is signed in as.
 * The app's first call says how images are resized; later calls get the same.
 */
export function imageStorage(
  client: SupabaseClient,
  resizing: ImageResizing = "off",
): ImageStorage {
  let storage = byClient.get(client);
  if (!storage) {
    storage = supabaseImageStorage(client, resizing);
    byClient.set(client, storage);
  }
  return storage;
}
