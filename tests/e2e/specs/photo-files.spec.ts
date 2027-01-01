import { randomUUID } from "node:crypto";

import { createClient, type SupabaseClient } from "@supabase/supabase-js";

import { expect, test } from "../fixtures/test.ts";

/** Who may delete a photo's file from the storage (RLS level, no page). */

const PASSWORD = "e2e-Photo-files-pw-1!";
const BUCKET = "pin-photos";

function env(name: string): string {
  const value = process.env[name]?.trim();
  if (!value) throw new Error(`Missing ${name}`);
  return value;
}

function client(key: string): SupabaseClient {
  return createClient(env("SUPABASE_URL"), env(key), {
    auth: { autoRefreshToken: false, persistSession: false },
  });
}

test.describe("files of pin photos", () => {
  test.skip(
    ({ isMobile }) => isMobile,
    "No page is involved, so one project is enough",
  );

  const admin = client("SUPABASE_SECRET_KEY");
  const userIds: string[] = [];
  const paths: string[] = [];
  let mapId: string;
  let editor: SupabaseClient;
  let viewer: SupabaseClient;

  async function createMember(role: "owner" | "editor" | "viewer") {
    const email = `e2e-files-${role}-${randomUUID().slice(0, 8)}@example.test`;
    const { data, error } = await admin.auth.admin.createUser({
      email,
      password: PASSWORD,
      email_confirm: true,
    });
    if (error) throw error;
    userIds.push(data.user.id);
    if (role === "owner") {
      const { data: map, error: mapError } = await admin
        .from("maps")
        .select("id")
        .eq("created_by_user_id", data.user.id)
        .single();
      if (mapError) throw mapError;
      mapId = map.id as string;
    } else {
      const { error: memberError } = await admin
        .from("map_members")
        .insert({ map_id: mapId, user_id: data.user.id, role });
      if (memberError) throw memberError;
    }
    const member = client("VITE_SUPABASE_PUBLISHABLE_KEY");
    const { error: signInError } = await member.auth.signInWithPassword({
      email,
      password: PASSWORD,
    });
    if (signInError) throw signInError;
    return member;
  }

  /** Stored with the secret key, as the import functions do: the file has no uploader. */
  async function importFile(): Promise<string> {
    const path = `${mapId}/${randomUUID()}/gp-${randomUUID()}.jpg`;
    const { error } = await admin.storage
      .from(BUCKET)
      .upload(path, new Blob(["photo"], { type: "image/jpeg" }));
    if (error) throw error;
    paths.push(path);
    return path;
  }

  async function isStored(path: string): Promise<boolean> {
    return (await admin.storage.from(BUCKET).exists(path)).data;
  }

  test.beforeAll(async () => {
    await createMember("owner");
    editor = await createMember("editor");
    viewer = await createMember("viewer");
  });

  test.afterAll(async () => {
    if (paths.length) await admin.storage.from(BUCKET).remove(paths);
    for (const id of userIds.reverse()) {
      await admin.from("maps").delete().eq("created_by_user_id", id);
      await admin.auth.admin.deleteUser(id);
    }
  });

  test("an editor deletes an imported photo's file", async () => {
    const path = await importFile();
    await editor.storage.from(BUCKET).remove([path]);
    expect(await isStored(path)).toBe(false);
  });

  test("a viewer cannot delete a photo's file", async () => {
    const path = await importFile();
    await viewer.storage.from(BUCKET).remove([path]);
    expect(await isStored(path)).toBe(true);
  });
});
