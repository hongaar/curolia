import { supabase } from "@/lib/supabase";
import type { Photo } from "@/types/database";

/** The photo that stands for a pin: the chosen cover, else the first photo. */
export function pinCoverPhoto<T extends Pick<Photo, "is_cover" | "sort_order">>(
  photos: readonly T[],
): T | null {
  let first: T | null = null;
  for (const photo of photos) {
    if (photo.is_cover) return photo;
    if (!first || photo.sort_order < first.sort_order) first = photo;
  }
  return first;
}

/** Marks one photo as the chosen cover; `null` goes back to the first photo. */
export function withPinCover(photos: Photo[], photoId: string | null): Photo[] {
  return photos.map((p) => ({ ...p, is_cover: p.id === photoId }));
}

/** Saves the chosen cover; `null` goes back to the first photo. */
export async function persistPinCover(
  pinId: string,
  photoId: string | null,
): Promise<void> {
  const { error } = photoId
    ? await supabase.from("photos").update({ is_cover: true }).eq("id", photoId)
    : await supabase
        .from("photos")
        .update({ is_cover: false })
        .eq("pin_id", pinId)
        .eq("is_cover", true);
  if (error) throw error;
}
