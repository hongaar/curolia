import { edgeInvokeError } from "@curolia/plugin-oauth";
import type { SupabaseClient } from "@supabase/supabase-js";
import type { LastfmPinPayload } from "./lastfm-pin-data";

export type LastfmSyncResponse =
  | {
      skippedReason: "no_pin_date" | "map_plugin_disabled";
      cleared?: boolean;
    }
  | {
      synced: true;
      payload: LastfmPinPayload;
    };

/** Throws on failure so the pin card shows the reason instead of "no scrobbles". */
export async function lastfmSyncPinListening(
  supabase: SupabaseClient,
  pinId: string,
): Promise<LastfmSyncResponse> {
  const { data, error } = await supabase.functions.invoke<LastfmSyncResponse>(
    "lastfm",
    { body: { action: "sync_top_tracks", pinId } },
  );
  if (error) throw await edgeInvokeError(error);
  if (!data || typeof data !== "object") {
    throw new Error("lastfm_sync_invalid_response");
  }
  return data;
}
