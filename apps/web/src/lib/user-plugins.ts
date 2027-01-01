import type { Json } from "@/lib/database.types";
import { supabase } from "@/lib/supabase";
import type { UserPlugin } from "@/types/database";

/** The person's choices for every plugin they have touched. */
export async function fetchUserPlugins(userId: string): Promise<UserPlugin[]> {
  const { data, error } = await supabase
    .from("user_plugins")
    .select("*")
    .eq("user_id", userId);
  if (error) throw error;
  return (data ?? []) as UserPlugin[];
}

/** Turns a plugin on or off for the person and keeps what they had set up. */
export async function setPluginEnabled(
  userId: string,
  current: UserPlugin | undefined,
  pluginTypeId: string,
  enabled: boolean,
): Promise<void> {
  const { error } = await supabase.from("user_plugins").upsert(
    {
      user_id: userId,
      plugin_type_id: pluginTypeId,
      enabled,
      config: (current?.config ?? {}) as NonNullable<Json>,
      status: enabled ? (current?.status ?? "pending") : "disabled",
    },
    { onConflict: "user_id,plugin_type_id" },
  );
  if (error) throw error;
}
