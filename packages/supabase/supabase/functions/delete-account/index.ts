import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";
import { confirms, deleteAccount } from "./delete-account.ts";

/**
 * Deletes the account of the person who calls it, for good: `POST { "confirm": "<their email>" }`
 * with their session. What goes and what stays is written in the migration that adds
 * `public.delete_account`.
 */

function cors(): HeadersInit {
  return {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Headers":
      "authorization, x-client-info, apikey, content-type",
    "Access-Control-Allow-Methods": "POST, OPTIONS",
  };
}

function jsonResponse(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...cors(), "Content-Type": "application/json" },
  });
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors() });
  if (req.method !== "POST") {
    return jsonResponse(405, { error: "method_not_allowed" });
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const secretKey = JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS") ?? "{}")
    .default as string | undefined;
  if (!supabaseUrl || !secretKey) {
    return jsonResponse(500, { error: "supabase_env_missing" });
  }
  const admin = createClient(supabaseUrl, secretKey);

  // Asks the sign-in service, so a session that was signed out elsewhere no longer counts.
  const jwt =
    req.headers.get("Authorization")?.replace(/^Bearer\s+/i, "") ?? "";
  const { data, error } = await admin.auth.getUser(jwt);
  const user = data?.user;
  if (!jwt || error || !user)
    return jsonResponse(401, { error: "unauthorized" });

  const body = await req.json().catch(() => null);
  if (!confirms(body?.confirm, user.email)) {
    return jsonResponse(400, { error: "not_confirmed" });
  }

  try {
    const filesLeft = await deleteAccount({
      files: async () => {
        const { data, error } = await admin.rpc("account_files", {
          p_user_id: user.id,
        });
        if (error) throw error;
        return data ?? [];
      },
      deleteAccount: async () => {
        const { error } = await admin.rpc("delete_account", {
          p_user_id: user.id,
        });
        if (error) throw error;
      },
      remove: async (bucket, paths) => {
        const { error } = await admin.storage.from(bucket).remove(paths);
        if (error) throw error;
      },
    });
    console.log(`delete-account: deleted an account, ${filesLeft} files left`);
    return jsonResponse(200, { deleted: true });
  } catch (error) {
    console.error("delete-account failed", error);
    return jsonResponse(500, { error: "delete_failed" });
  }
});
