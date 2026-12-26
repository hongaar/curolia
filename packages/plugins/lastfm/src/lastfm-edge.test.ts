import type { SupabaseClient } from "@supabase/supabase-js";
import { describe, expect, it, vi } from "vitest";
import { lastfmSyncPinListening } from "./lastfm-edge";

function clientReturning(result: { data: unknown; error: unknown }) {
  const invoke = vi.fn().mockResolvedValue(result);
  return {
    invoke,
    supabase: { functions: { invoke } } as unknown as SupabaseClient,
  };
}

describe("lastfmSyncPinListening", () => {
  it("throws a generic error without upstream details when the Edge Function fails", async () => {
    const error = Object.assign(
      new Error("Edge Function returned a non-2xx status code"),
      {
        context: new Response(
          JSON.stringify({
            error: "lastfm_api_error",
            message: "Invalid API key",
            code: 10,
          }),
          { status: 502 },
        ),
      },
    );
    const { supabase } = clientReturning({ data: null, error });

    await expect(lastfmSyncPinListening(supabase, "pin-1")).rejects.toThrow(
      /^lastfm_sync_failed$/,
    );
  });

  it("throws when the response is not an object", async () => {
    const { supabase } = clientReturning({ data: null, error: null });

    await expect(lastfmSyncPinListening(supabase, "pin-1")).rejects.toThrow(
      "lastfm_sync_invalid_response",
    );
  });

  it("returns the sync result on success", async () => {
    const data = { skippedReason: "no_pin_date", cleared: true };
    const { supabase, invoke } = clientReturning({ data, error: null });

    await expect(lastfmSyncPinListening(supabase, "pin-1")).resolves.toEqual(
      data,
    );
    expect(invoke).toHaveBeenCalledWith("lastfm", {
      body: { action: "sync_top_tracks", pinId: "pin-1" },
    });
  });
});
