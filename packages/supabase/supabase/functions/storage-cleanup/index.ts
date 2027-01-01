import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";
import { cleanUp } from "./clean-up.ts";

// The daily job in the database calls this with the secret that plugin syncing uses too.
const DISPATCH_SECRET_ENV = "PLUGIN_SYNC_DISPATCH_SECRET";

function jsonResponse(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

Deno.serve(async (req) => {
  if (req.method !== "POST") {
    return jsonResponse(405, { error: "method_not_allowed" });
  }
  const secret = Deno.env.get(DISPATCH_SECRET_ENV);
  if (!secret) return jsonResponse(500, { error: "dispatch_secret_missing" });
  if (req.headers.get("Authorization") !== `Bearer ${secret}`) {
    return jsonResponse(401, { error: "unauthorized" });
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const secretKey = JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS") ?? "{}")
    .default as string | undefined;
  if (!supabaseUrl || !secretKey) {
    return jsonResponse(500, { error: "supabase_env_missing" });
  }
  const admin = createClient(supabaseUrl, secretKey);

  try {
    const deleted = await cleanUp({
      nextFiles: async () => {
        const { data, error } = await admin.rpc("next_unused_files");
        if (error) throw error;
        return data ?? [];
      },
      remove: async (bucket, paths) => {
        const { error } = await admin.storage.from(bucket).remove(paths);
        if (error) throw error;
      },
      recordDeleted: async (bucket, paths) => {
        const { data, error } = await admin.rpc("record_deleted_files", {
          p_bucket_id: bucket,
          p_paths: paths,
        });
        if (error) throw error;
        return data ?? 0;
      },
    });
    console.log(`storage-cleanup: deleted ${deleted} files`);
    return jsonResponse(200, { deleted });
  } catch (error) {
    console.error("storage-cleanup failed", error);
    return jsonResponse(500, { error: "cleanup_failed" });
  }
});
