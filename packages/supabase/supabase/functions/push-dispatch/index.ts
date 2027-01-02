import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";
import { accessToken, type PushRow, send, type ServiceAccount } from "./fcm.ts";

function jsonResponse(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

// The database calls this when a notification is made, and every minute while messages wait.
Deno.serve(async (req) => {
  if (req.method !== "POST") {
    return jsonResponse(405, { error: "method_not_allowed" });
  }
  const secret = Deno.env.get("PUSH_DISPATCH_SECRET");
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
  const serviceAccount = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON");
  if (!serviceAccount) {
    return jsonResponse(500, { error: "firebase_service_account_missing" });
  }

  try {
    const account = JSON.parse(serviceAccount) as ServiceAccount;
    // First, so that messages are not taken while nothing can be sent.
    const token = await accessToken(account);

    const admin = createClient(supabaseUrl, secretKey);
    const { data, error } = await admin.rpc("claim_push_notifications");
    if (error) throw error;

    const counts = { sent: 0, gone: 0, refused: 0, retry: 0 };
    await Promise.all(
      ((data ?? []) as PushRow[]).map(async (row) => {
        const result = await send(account.project_id, token, row);
        counts[result.outcome] += 1;
        const now = new Date().toISOString();
        const { error: saveError } = await admin
          .from("push_notification_outbox")
          .update(
            result.outcome === "sent"
              ? {
                  status: "sent",
                  sent_at: now,
                  updated_at: now,
                  last_error: null,
                }
              : {
                  status: result.outcome === "retry" ? "pending" : "failed",
                  updated_at: now,
                  last_error: result.error,
                },
          )
          .eq("id", row.id);
        if (saveError) console.error("Result not saved", row.id, saveError);
        if (result.outcome === "gone") {
          const { error: removeError } = await admin
            .from("push_tokens")
            .delete()
            .eq("token", row.token);
          if (removeError) console.error("Phone not removed", removeError);
        } else if (result.outcome !== "sent") {
          console.error("Push not sent", row.id, result.error);
        }
      }),
    );
    return jsonResponse(200, counts);
  } catch (error) {
    console.error("push-dispatch failed", error);
    return jsonResponse(500, { error: "dispatch_failed" });
  }
});
