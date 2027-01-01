import { fitImage } from "@/lib/fit-image";
import { images } from "@/lib/image-storage";
import { supabase } from "@/lib/supabase";
import type { Photo } from "@/types/database";

const MAX_MAP_COVER_SIDE = 2048;

const COVER_EXT_TO_MIME: Record<string, string> = {
  jpg: "image/jpeg",
  jpeg: "image/jpeg",
  png: "image/png",
  gif: "image/gif",
  webp: "image/webp",
};

export function extFromStoragePath(path: string): string | null {
  const match = path.trim().match(/\.([a-z0-9]+)$/i);
  if (!match) return null;
  const ext = match[1]!.toLowerCase();
  if (ext === "jpeg") return "jpg";
  return COVER_EXT_TO_MIME[ext] ? ext : null;
}

function coverMimeForExt(ext: string): string {
  return COVER_EXT_TO_MIME[ext] ?? `image/${ext === "jpg" ? "jpeg" : ext}`;
}

/** Public map-cover URLs are stable per map + extension; bust cache after upsert. */
export function mapCoverPublicUrl(
  storagePath: string,
  versionMs: number = Date.now(),
): string {
  const url = images.publicUrl("map-covers", storagePath);
  return `${url}${url.includes("?") ? "&" : "?"}v=${versionMs}`;
}

async function uploadMapCover(mapId: string, image: Blob): Promise<string> {
  const { blob, ext } = await fitImage(image, MAX_MAP_COVER_SIDE);
  const path = `${mapId}/cover.${ext}`;
  await images.upload("map-covers", path, blob, { replace: true });
  return mapCoverPublicUrl(path);
}

export async function setMapCoverFromPinPhoto(
  mapId: string,
  photo: Pick<Photo, "id" | "storage_path">,
): Promise<string> {
  const storagePath = photo.storage_path?.trim();
  if (!storagePath) throw new Error("Photo file is missing.");

  const ext = extFromStoragePath(storagePath);
  if (!ext) throw new Error("Unsupported image format.");

  const data = await images.download("pin-photos", storagePath);

  const publicUrl = await uploadMapCover(
    mapId,
    data.slice(0, data.size, coverMimeForExt(ext)),
  );
  const { error: dbError } = await supabase
    .from("maps")
    .update({
      cover_url: publicUrl,
      cover_photo_id: photo.id,
      updated_at: new Date().toISOString(),
    })
    .eq("id", mapId);
  if (dbError) throw dbError;
  return publicUrl;
}

export async function setMapCoverFromFile(
  mapId: string,
  file: File,
): Promise<string> {
  const publicUrl = await uploadMapCover(mapId, file);
  const { error: dbError } = await supabase
    .from("maps")
    .update({
      cover_url: publicUrl,
      cover_photo_id: null,
      updated_at: new Date().toISOString(),
    })
    .eq("id", mapId);
  if (dbError) throw dbError;
  return publicUrl;
}

export async function removeMapCover(mapId: string): Promise<void> {
  // A file that stays behind is no reason to keep the cover.
  await images.removeFolder("map-covers", mapId).catch(console.error);
  const { error } = await supabase
    .from("maps")
    .update({
      cover_url: null,
      cover_photo_id: null,
      updated_at: new Date().toISOString(),
    })
    .eq("id", mapId);
  if (error) throw error;
}
