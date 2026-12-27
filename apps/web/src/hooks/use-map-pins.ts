import type { PinWithTags } from "@/lib/pin-with-tags";
import { supabase } from "@/lib/supabase";
import { useQuery } from "@tanstack/react-query";

async function fetchMapPins(mapId: string): Promise<PinWithTags[]> {
  const { data, error } = await supabase
    .from("pins")
    .select(
      `*,
      pin_tags ( tag_id, tags ( id, name, color, icon_emoji ) ),
      photos ( id, storage_path, sort_order )`,
    )
    .eq("map_id", mapId)
    .order("date", { ascending: false, nullsFirst: false });
  if (error) throw error;
  return (data ?? []) as PinWithTags[];
}

/**
 * All pins on a map, newest first and undated last. The map, blog, and gallery
 * share this query, so switching between them does not download the pins again.
 */
export function useMapPins(
  mapId: string | null | undefined,
  { enabled = true }: { enabled?: boolean } = {},
) {
  return useQuery({
    queryKey: ["pins", mapId],
    queryFn: () => (mapId ? fetchMapPins(mapId) : []),
    enabled: Boolean(mapId) && enabled,
  });
}
