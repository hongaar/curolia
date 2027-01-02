import { randomUUID } from "node:crypto";

import { createClient, type SupabaseClient } from "@supabase/supabase-js";

import { expect, test } from "../fixtures/test.ts";

/** Names that nobody can take as their profile URL (database level, no page). */

function env(name: string): string {
  const value = process.env[name]?.trim();
  if (!value) throw new Error(`Missing ${name}`);
  return value;
}

test.describe("reserved profile names", () => {
  test.skip(
    ({ isMobile }) => isMobile,
    "No page is involved, so one project is enough",
  );

  const options = { auth: { autoRefreshToken: false, persistSession: false } };
  const admin: SupabaseClient = createClient(
    env("SUPABASE_URL"),
    env("SUPABASE_SECRET_KEY"),
    options,
  );
  const person: SupabaseClient = createClient(
    env("SUPABASE_URL"),
    env("VITE_SUPABASE_PUBLISHABLE_KEY"),
    options,
  );
  const users: string[] = [];

  async function signUp(displayName: string) {
    const email = `e2e-${randomUUID()}@example.test`;
    const password = randomUUID();
    const { data, error } = await admin.auth.admin.createUser({
      email,
      password,
      email_confirm: true,
      user_metadata: { display_name: displayName },
    });
    if (error) throw error;
    users.push(data.user.id);
    return { id: data.user.id, email, password };
  }

  async function slugOf(id: string): Promise<string> {
    const { data, error } = await admin
      .from("profiles")
      .select("slug")
      .eq("id", id)
      .single();
    if (error) throw error;
    return data.slug as string;
  }

  /** The name the database gives to someone who asks for `desired`. */
  async function claim(desired: string): Promise<string> {
    const { data, error } = await person.rpc("profile_claim_slug", {
      p_profile_id: users[0],
      p_desired: desired,
    });
    if (error) throw error;
    return data as string;
  }

  test.beforeAll(async () => {
    const { email, password } = await signUp(`E2E ${randomUUID()}`);
    const { error } = await person.auth.signInWithPassword({ email, password });
    if (error) throw error;
  });

  test.afterAll(async () => {
    for (const id of users) {
      await admin.from("maps").delete().eq("created_by_user_id", id);
      await admin.auth.admin.deleteUser(id);
    }
  });

  test("the name of a page gets a number", async () => {
    for (const name of ["login", "about", "whats-new"]) {
      expect(await claim(name)).toMatch(new RegExp(`^${name}-\\d+$`));
    }
  });

  test("names that look official are refused in every form", async () => {
    const names = [
      "admin",
      "Admin 1",
      "admin2",
      "a-d-m-i-n",
      "anna-admin",
      "customer-support-nl",
      "sysadmin",
      "staff-3",
      "curolia",
      "curolia-team",
      "mycurolia",
      "cur-olia",
    ];
    for (const name of names) {
      expect(await claim(name), name).toMatch(/^user-[0-9a-f]{8}(-\d+)?$/);
    }
  });

  test("ordinary names stay free", async () => {
    const names = [
      "badminton-fan",
      "joe-root",
      "peter-staff",
      "supportive-sam",
      "map-lover",
      "roadmin",
    ];
    for (const name of names) {
      const unique = `${name}-x${randomUUID().slice(0, 6)}`;
      expect(await claim(unique)).toBe(unique);
    }
  });

  test("a new account called Admin gets a neutral name", async () => {
    const { id } = await signUp("Admin");
    expect(await slugOf(id)).toMatch(/^user-[0-9a-f]{8}$/);
  });

  test("saving past the form does not help", async () => {
    const { error } = await person
      .from("profiles")
      .update({ slug: "admin-1" })
      .eq("id", users[0]);
    if (error) throw error;
    expect(await slugOf(users[0])).toMatch(/^user-[0-9a-f]{8}$/);
  });

  test("an old address cannot be a reserved name", async () => {
    await person
      .from("profile_slug_redirects")
      .insert({ slug: "admin-7", profile_id: users[0] });
    const { data, error } = await admin
      .from("profile_slug_redirects")
      .select("slug")
      .eq("slug", "admin-7");
    if (error) throw error;
    expect(data).toEqual([]);
  });
});
