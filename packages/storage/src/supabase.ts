import type { SupabaseClient } from "@supabase/supabase-js";

import { cachedPhotoUrls } from "./photo-url-cache";
import type { ImageStorage } from "./types";

const PHOTOS = "pin-photos";

function supabaseImageStorage(client: SupabaseClient): ImageStorage {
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

const byClient = new WeakMap<object, ImageStorage>();

/** The app's image storage, for whoever this Supabase client is signed in as. */
export function imageStorage(client: SupabaseClient): ImageStorage {
  let storage = byClient.get(client);
  if (!storage) {
    storage = supabaseImageStorage(client);
    byClient.set(client, storage);
  }
  return storage;
}
