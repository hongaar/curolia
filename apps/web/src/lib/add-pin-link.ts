import { fetchLinkMetadata, normalizeUrlInput } from "@/lib/pin-links";
import { supabase } from "@/lib/supabase";

/**
 * Adds a link to a pin, with the title, text and pictures its page gives. A page that gives
 * nothing still gets its link.
 */
export async function addPinLink({
  pinId,
  mapId,
  rawUrl,
  sortOrder,
}: {
  pinId: string;
  mapId: string;
  rawUrl: string;
  sortOrder: number;
}): Promise<void> {
  const normalized = normalizeUrlInput(rawUrl);
  if (!normalized) throw new Error("Enter a valid http(s) URL.");
  let title: string | null = null;
  let description: string | null = null;
  let imageUrl: string | null = null;
  let faviconUrl: string | null = null;
  let urlToStore = normalized;
  try {
    const meta = await fetchLinkMetadata(normalized);
    title = meta.title;
    description = meta.description;
    imageUrl = meta.imageUrl;
    faviconUrl = meta.faviconUrl;
    urlToStore = meta.finalUrl || normalized;
  } catch (e) {
    console.warn("link metadata fetch failed", e);
  }
  const { error } = await supabase.from("pin_links").insert({
    map_id: mapId,
    pin_id: pinId,
    url: urlToStore,
    title,
    description,
    image_url: imageUrl,
    favicon_url: faviconUrl,
    sort_order: sortOrder,
  });
  if (error) throw error;
}
