import type { SupabaseClient } from "@supabase/supabase-js";

import type { Database } from "@/lib/database.types";
import { shareInFlight } from "@/lib/share-in-flight";
import { supabase } from "@/lib/supabase";

export type ResolvedMapSlug = {
  mapId: string;
  canonicalSlug: string;
  redirected: boolean;
};

/**
 * Resolve a map within an owner profile by current slug or redirect slug.
 * Opening a page asks from several places at once; those share one request.
 */
export async function resolveMapByOwnerSlug(
  ownerId: string,
  slug: string,
  client: SupabaseClient<Database> = supabase,
): Promise<ResolvedMapSlug | null> {
  const slugNorm = slug.trim().toLowerCase();
  if (!slugNorm) return null;
  return shareInFlight(client, `map-slug:${ownerId}/${slugNorm}`, () =>
    requestMapByOwnerSlug(ownerId, slugNorm, client),
  );
}

async function requestMapByOwnerSlug(
  ownerId: string,
  slugNorm: string,
  client: SupabaseClient<Database>,
): Promise<ResolvedMapSlug | null> {
  const { data: map, error: mapErr } = await client
    .from("maps")
    .select("id, slug")
    .eq("created_by_user_id", ownerId)
    .eq("slug", slugNorm)
    .maybeSingle();
  if (mapErr) throw mapErr;
  if (map) {
    return { mapId: map.id, canonicalSlug: map.slug, redirected: false };
  }

  const { data: redirect, error: redirectErr } = await client
    .from("map_slug_redirects")
    .select("map_id")
    .eq("owner_id", ownerId)
    .eq("slug", slugNorm)
    .maybeSingle();
  if (redirectErr) throw redirectErr;
  if (!redirect) return null;

  const { data: target, error: targetErr } = await client
    .from("maps")
    .select("id, slug")
    .eq("id", redirect.map_id)
    .maybeSingle();
  if (targetErr) throw targetErr;
  if (!target) return null;

  return {
    mapId: target.id,
    canonicalSlug: target.slug,
    redirected: true,
  };
}
