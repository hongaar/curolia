import type { SupabaseClient } from "@supabase/supabase-js";

import type { Database } from "@/lib/database.types";
import { fetchPublicMapByRoute } from "@/lib/fetch-public-map";
import { externalPhotoDisplayUrl } from "@/lib/photo-display-url";
import { formatPinDateRange } from "@/lib/pin-dates";
import { resolvePinByMapSlug } from "@/lib/resolve-pin-slug";
import { matchSsrRoute } from "@/ssr/routes";
import { pinLocationLabel } from "@curolia/services/geocoding";

/**
 * What the content editor copies when a story is pulled from a pin. Only pins
 * on maps anyone can open are answered.
 */
export type PinStory = {
  /** Address of the pin, without the site. */
  link: string;
  title: string;
  /** When and where, such as "2 to 6 August 2023, Tsavo, Kenya". */
  when: string;
  paragraphs: string[];
  /** In the order of the pin, the cover first. The addresses stop working after an hour. */
  photos: { url: string; width: number | null; height: number | null }[];
};

const PHOTO_URL_SECONDS = 60 * 60;

/** The pin's text as plain paragraphs, without the marks of Markdown. */
export function storyParagraphs(description: string | null): string[] {
  return (description ?? "")
    .split(/\n\s*\n/)
    .map((block) =>
      block
        .replace(/!\[[^\]]*\]\([^)]*\)/g, "")
        .replace(/\[([^\]]*)\]\([^)]*\)/g, "$1")
        .replace(/^\s{0,3}(#{1,6}|>|[-*+])\s+/gm, "")
        .replace(/(\*\*|__|\*|_|`)/g, "")
        .replace(/\s*\n\s*/g, " ")
        .trim(),
    )
    .filter(Boolean);
}

/** The path of a pin's page in `url`, which may be a whole address or a path. */
export function pinPathFromUrl(url: string): string | null {
  try {
    const { pathname } = new URL(url.trim(), "https://curolia.com");
    return matchSsrRoute(pathname)?.kind === "pin" ? pathname : null;
  } catch {
    return null;
  }
}

export async function loadPinStory(
  url: string,
  client: SupabaseClient<Database>,
): Promise<PinStory | null> {
  const path = pinPathFromUrl(url);
  const match = path ? matchSsrRoute(path) : null;
  if (!path || match?.kind !== "pin") return null;

  const map = await fetchPublicMapByRoute(
    match.profileSlug,
    match.mapSlug,
    client,
  );
  if (!map) return null;
  const resolved = await resolvePinByMapSlug(map.id, match.pinSlug, client);
  if (!resolved) return null;

  const [pinResult, photosResult] = await Promise.all([
    client
      .from("pins")
      .select(
        "title, description, date, end_date, geocode, location_label_detail, lat, lng",
      )
      .eq("id", resolved.pinId)
      .maybeSingle(),
    client
      .from("photos")
      .select("storage_path, external_ref, width, height, is_cover, sort_order")
      .eq("pin_id", resolved.pinId)
      .order("is_cover", { ascending: false })
      .order("sort_order", { ascending: true }),
  ]);
  if (pinResult.error) throw pinResult.error;
  if (photosResult.error) throw photosResult.error;
  const pin = pinResult.data;
  if (!pin) return null;

  const rows = photosResult.data ?? [];
  const storagePaths = rows.flatMap((row) =>
    row.storage_path ? [row.storage_path] : [],
  );
  const signedUrls = new Map<string, string>();
  if (storagePaths.length > 0) {
    const { data, error } = await client.storage
      .from("pin-photos")
      .createSignedUrls(storagePaths, PHOTO_URL_SECONDS);
    if (error) throw error;
    for (const item of data ?? []) {
      if (item.path && item.signedUrl)
        signedUrls.set(item.path, item.signedUrl);
    }
  }

  const when = [
    pin.date ? formatPinDateRange(pin.date, pin.end_date, "en-GB") : "",
    pinLocationLabel(pin),
  ]
    .filter(Boolean)
    .join(", ");

  return {
    link: path.replace(/\/$/, ""),
    title: pin.title?.trim() ?? "",
    when,
    paragraphs: storyParagraphs(pin.description),
    photos: rows.flatMap((row) => {
      const photoUrl =
        (row.storage_path && signedUrls.get(row.storage_path)) ||
        externalPhotoDisplayUrl(
          row.external_ref as Record<string, unknown> | null,
        );
      return photoUrl
        ? [{ url: photoUrl, width: row.width, height: row.height }]
        : [];
    }),
  };
}
