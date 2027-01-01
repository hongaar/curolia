import { execFileSync } from "node:child_process";
import { randomUUID } from "node:crypto";
import path from "node:path";
import { fileURLToPath } from "node:url";

import { createClient, type SupabaseClient } from "@supabase/supabase-js";

import { expect, test } from "../fixtures/test.ts";

/**
 * Which stored files the daily cleanup finds and may delete (database level,
 * no page). Nothing is really deleted here: that is `clean-up.test.ts`.
 */

const supabaseDir = path.resolve(
  path.dirname(fileURLToPath(import.meta.url)),
  "../../../packages/supabase",
);

function env(name: string): string {
  const value = process.env[name]?.trim();
  if (!value) throw new Error(`Missing ${name}`);
  return value;
}

/** For the private schema, which the API does not serve. */
function sql(statement: string): void {
  execFileSync("npx", ["supabase", "db", "query", statement], {
    cwd: supabaseDir,
    stdio: "pipe",
  });
}

test.describe("storage cleanup", () => {
  test.skip(
    ({ isMobile }) => isMobile,
    "No page is involved, so one project is enough",
  );

  const admin: SupabaseClient = createClient(
    env("SUPABASE_URL"),
    env("SUPABASE_SECRET_KEY"),
    { auth: { autoRefreshToken: false, persistSession: false } },
  );
  const folder = `e2e-${randomUUID()}`;
  const stored = new Map<string, string[]>();
  let userId: string;
  let mapId: string;

  async function store(bucket: string, file: string): Promise<string> {
    const { error } = await admin.storage
      .from(bucket)
      .upload(file, new Blob(["photo"], { type: "image/jpeg" }));
    if (error) throw error;
    stored.set(bucket, [...(stored.get(bucket) ?? []), file]);
    return file;
  }

  function publicUrl(bucket: string, file: string): string {
    return `${admin.storage.from(bucket).getPublicUrl(file).data.publicUrl}?v=1`;
  }

  async function createPin(): Promise<string> {
    const { data, error } = await admin
      .from("pins")
      .insert({ map_id: mapId, title: "Cleanup", lat: 52, lng: 5 })
      .select("id")
      .single();
    if (error) throw error;
    return data.id as string;
  }

  async function addPhoto(pinId: string, file: string): Promise<void> {
    const { error } = await admin
      .from("photos")
      .insert({ map_id: mapId, pin_id: pinId, storage_path: file });
    if (error) throw error;
  }

  /** Runs the daily search, then lets the files it has found wait for `days`. */
  function search({ days = 0, minAge = "0" } = {}): void {
    sql(
      `do $$ begin
        perform private.refresh_unused_files('${minAge}');
        update private.unused_files set found_at = now() - interval '${days} days'
          where path like '${folder}%';
      end $$;`,
    );
  }

  function setDeleting(value: "on" | "off"): void {
    sql(
      `update private.worker_config set value = '${value}' where key = 'unused_files_delete'`,
    );
  }

  /** This test's files that may be deleted now. */
  async function mayDelete(minAge = "0"): Promise<string[]> {
    const { data, error } = await admin.rpc("next_unused_files", {
      p_limit: 1000,
      p_min_age: minAge,
    });
    if (error) throw error;
    return (data as { bucket_id: string; path: string }[])
      .filter((file) => file.path.startsWith(folder))
      .map((file) => `${file.bucket_id}/${file.path.slice(folder.length + 1)}`)
      .sort();
  }

  test.beforeAll(async () => {
    const { data, error } = await admin.auth.admin.createUser({
      email: `${folder}@example.test`,
      password: randomUUID(),
      email_confirm: true,
    });
    if (error) throw error;
    userId = data.user.id;
    const { data: map, error: mapError } = await admin
      .from("maps")
      .select("id")
      .eq("created_by_user_id", userId)
      .single();
    if (mapError) throw mapError;
    mapId = map.id as string;
    setDeleting("on");
  });

  test.afterEach(async () => {
    for (const [bucket, files] of stored)
      await admin.storage.from(bucket).remove(files);
    stored.clear();
    await admin.from("pins").delete().eq("map_id", mapId);
    sql(`delete from private.unused_files where path like '${folder}%'`);
  });

  test.afterAll(async () => {
    setDeleting("off");
    await admin.from("maps").delete().eq("created_by_user_id", userId);
    await admin.auth.admin.deleteUser(userId);
  });

  test("finds unused files in every bucket", async () => {
    // A new bucket fails here until private.used_files and private.find_unused_files know it.
    const { data: buckets, error } = await admin.storage.listBuckets();
    if (error) throw error;
    for (const bucket of buckets) await store(bucket.id, `${folder}/a.jpg`);

    search({ days: 8 });
    expect(await mayDelete()).toEqual(
      buckets.map((bucket) => `${bucket.id}/a.jpg`).sort(),
    );
  });

  test("leaves files that are in use", async () => {
    await addPhoto(
      await createPin(),
      await store("pin-photos", `${folder}/pin.jpg`),
    );
    const avatar = await store("avatars", `${folder}/avatar.jpg`);
    const cover = await store("map-covers", `${folder}/cover.jpg`);
    const news = await store("changelog", `${folder}/news.jpg`);
    await store("pin-photos", `${folder}/unused.jpg`);
    const changes = await Promise.all([
      admin
        .from("profiles")
        .update({ avatar_url: publicUrl("avatars", avatar) })
        .eq("id", userId),
      admin
        .from("maps")
        .update({ cover_url: publicUrl("map-covers", cover) })
        .eq("id", mapId),
      admin.from("changelog_entries").insert({
        description: folder,
        image_url: publicUrl("changelog", news),
      }),
    ]);
    for (const { error } of changes) if (error) throw error;

    search({ days: 8 });
    const found = await mayDelete();
    await admin.from("changelog_entries").delete().eq("description", folder);
    expect(found).toEqual(["pin-photos/unused.jpg"]);
  });

  test("deletes the files of a deleted pin after a week", async () => {
    const pinId = await createPin();
    await addPhoto(pinId, await store("pin-photos", `${folder}/pin.jpg`));
    await admin.from("pins").delete().eq("id", pinId);

    search({ days: 6 });
    expect(await mayDelete()).toEqual([]);
    search({ days: 8 });
    expect(await mayDelete()).toEqual(["pin-photos/pin.jpg"]);
  });

  test("leaves a listed file that is used again", async () => {
    const file = await store("pin-photos", `${folder}/again.jpg`);
    search({ days: 8 });
    expect(await mayDelete()).toEqual(["pin-photos/again.jpg"]);

    const pinId = await createPin();
    await addPhoto(pinId, file);
    expect(await mayDelete()).toEqual([]);

    // Its week starts anew: the next search takes it off the list first.
    sql("select private.refresh_unused_files('0')");
    await admin.from("pins").delete().eq("id", pinId);
    sql("select private.refresh_unused_files('0')");
    expect(await mayDelete()).toEqual([]);
  });

  test("leaves files that were stored less than a day ago", async () => {
    await store("pin-photos", `${folder}/new.jpg`);
    search({ days: 8 });
    expect(await mayDelete("1 day")).toEqual([]);
  });

  test("deletes nothing while switched off or when it is too much", async () => {
    await store("pin-photos", `${folder}/one.jpg`);
    search({ days: 8 });
    setDeleting("off");
    expect(await mayDelete()).toEqual([]);
    setDeleting("on");
    expect(await mayDelete()).toHaveLength(1);

    await Promise.all(
      Array.from({ length: 25 }, (_, i) =>
        store("pin-photos", `${folder}/many-${i}.jpg`),
      ),
    );
    search({ days: 8 });
    expect(await mayDelete()).toEqual([]);
  });
});
