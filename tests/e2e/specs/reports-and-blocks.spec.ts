import { randomUUID } from "node:crypto";

import type { Page } from "@playwright/test";
import { createClient, type SupabaseClient } from "@supabase/supabase-js";

import { expect, test } from "../fixtures/test.ts";

/**
 * Reporting someone's comment, blocking and unblocking them, and an admin who
 * acts on the report. Temporary accounts are made per run and removed after.
 */

const PASSWORD = "e2e-Reports-pw-1!";
const COMMENT = "A comment that someone will report";

function env(name: string): string {
  const value = process.env[name]?.trim();
  if (!value) throw new Error(`Missing ${name}`);
  return value;
}

function createDbClient(key: string): SupabaseClient {
  return createClient(env("SUPABASE_URL"), env(key), {
    auth: { autoRefreshToken: false, persistSession: false },
  });
}

/** Returns the rows of a request that must succeed. */
function rows<T>({ data, error }: { data: T | null; error: unknown }): T {
  if (error) throw error;
  return data as T;
}

type Person = {
  id: string;
  email: string;
  slug: string;
  name: string;
  client: SupabaseClient;
};

test.describe("reports and blocks", () => {
  // Starts signed out, whatever account the other specs use.
  test.use({ storageState: { cookies: [], origins: [] } });

  const admin = createDbClient("SUPABASE_SECRET_KEY");
  let writer: Person;
  let reader: Person;
  let moderator: Person;
  const mapId = randomUUID();
  const pinId = randomUUID();
  const mapSlug = `reported-${mapId.slice(0, 6)}`;

  async function createPerson(label: string): Promise<Person> {
    const suffix = randomUUID().slice(0, 8);
    const email = `e2e-${label}-${suffix}@example.test`;
    const slug = `e2e-${label}-${suffix}`;
    const name = `E2E ${label} ${suffix}`;
    const { data, error } = await admin.auth.admin.createUser({
      email,
      password: PASSWORD,
      email_confirm: true,
    });
    if (error) throw error;
    rows(
      await admin
        .from("profiles")
        .update({
          slug,
          display_name: name,
          visibility: "public",
          onboarding_completed: true,
        })
        .eq("id", data.user.id),
    );
    const client = createDbClient("VITE_SUPABASE_PUBLISHABLE_KEY");
    const signIn = await client.auth.signInWithPassword({
      email,
      password: PASSWORD,
    });
    if (signIn.error) throw signIn.error;
    return { id: data.user.id, email, slug, name, client };
  }

  async function signIn(page: Page, person: Person, next: string) {
    await page.goto(`/login?next=${encodeURIComponent(next)}`);
    await page.locator("#email").fill(person.email);
    await page.locator("#password").fill(PASSWORD);
    await page.getByRole("button", { name: "Sign in", exact: true }).click();
    await page.waitForURL((url) => !url.pathname.startsWith("/login"));
  }

  const commentCount = async (person: Person) =>
    rows(
      await person.client.from("pin_comments").select("id").eq("pin_id", pinId),
    ).length;

  const mapCount = async (client: SupabaseClient) =>
    rows(await client.from("maps").select("id").eq("id", mapId)).length;

  test.beforeAll(async () => {
    [writer, reader, moderator] = await Promise.all([
      createPerson("writer"),
      createPerson("reader"),
      createPerson("moderator"),
    ]);
    rows(await admin.from("app_admins").insert({ user_id: moderator.id }));
    rows(
      await admin.from("maps").insert({
        id: mapId,
        name: "Reported map",
        slug: mapSlug,
        created_by_user_id: writer.id,
        visibility: "public",
      }),
    );
    rows(
      await admin
        .from("map_members")
        .upsert(
          { map_id: mapId, user_id: writer.id, role: "owner" },
          { onConflict: "map_id,user_id" },
        ),
    );
    rows(
      await admin.from("pins").insert({
        id: pinId,
        map_id: mapId,
        slug: "reported-pin",
        title: "Reported pin",
        lat: 52.37,
        lng: 4.9,
        created_by_user_id: writer.id,
      }),
    );
    rows(
      await admin.from("user_plugins").insert({
        user_id: writer.id,
        plugin_type_id: "comments",
        enabled: true,
      }),
    );
    rows(
      await admin.from("map_plugins").insert({
        map_id: mapId,
        plugin_type_id: "comments",
        enabled: true,
        config: { allowAnonymousComments: true },
      }),
    );
    rows(
      await writer.client.from("pin_comments").insert({
        pin_id: pinId,
        map_id: mapId,
        body: COMMENT,
        author_display_name: writer.name,
        author_user_id: writer.id,
      }),
    );
  });

  test.afterAll(async () => {
    const ids = [writer, reader, moderator].filter(Boolean).map((p) => p.id);
    rows(
      await admin.from("content_reports").delete().in("target_user_id", ids),
    );
    rows(await admin.from("maps").delete().in("created_by_user_id", ids));
    for (const id of ids) {
      const { error } = await admin.auth.admin.deleteUser(id);
      if (error) throw error;
    }
  });

  test("report a comment, block its writer and unblock them", async ({
    page,
  }) => {
    await signIn(page, reader, `/${writer.slug}/${mapSlug}/pin/reported-pin`);
    await expect(page.getByText(COMMENT)).toBeVisible();
    await page.getByRole("button", { name: "Report comment" }).click();
    const dialog = page.getByRole("dialog");
    await expect(
      dialog.getByRole("button", { name: "Send report" }),
    ).toBeDisabled();
    await dialog.getByText("Harassment or threats").click();
    await dialog.getByRole("textbox").fill("This is about me");
    await dialog.getByText(`Also block ${writer.name}`).click();
    await dialog.getByRole("button", { name: "Send report" }).click();

    // The map of someone who is blocked closes.
    await page.waitForURL((url) => !url.pathname.includes(mapSlug));
    await expect.poll(() => mapCount(reader.client)).toBe(0);
    expect(await commentCount(reader)).toBe(0);
    const follow = await writer.client.rpc("follow_profile", {
      p_following_id: reader.id,
    });
    expect(follow.error?.message).toBe("Profile is not followable");

    await page.goto("/settings");
    await page.getByRole("button", { name: `Unblock ${writer.name}` }).click();
    await expect(page.getByText("You haven't blocked anyone.")).toBeVisible();
    expect(await mapCount(reader.client)).toBe(1);
    expect(await commentCount(reader)).toBe(1);
  });

  test("block someone on their profile", async ({ page }) => {
    await signIn(page, reader, `/${writer.slug}`);
    await page.getByRole("button", { name: "More options" }).click();
    await page.getByRole("menuitem", { name: `Block ${writer.name}` }).click();
    await page
      .getByRole("dialog")
      .getByRole("button", { name: "Block", exact: true })
      .click();
    await expect(page.getByText(`You blocked ${writer.name}`)).toBeVisible();
    await page.getByRole("button", { name: "Unblock" }).click();
    await expect(
      page.getByRole("link", { name: /Reported map/ }),
    ).toBeVisible();
  });

  test("an admin hides and restores a reported map", async ({ page }) => {
    page.on("dialog", (dialog) => void dialog.accept());
    rows(
      await reader.client.rpc("report_content", {
        p_target_type: "map",
        p_target_id: mapId,
        p_reason: "spam",
        p_details: "Only adverts",
      }),
    );
    await signIn(page, moderator, "/reports");
    await expect(page.getByText("Only adverts")).toBeVisible();
    await page.getByRole("button", { name: "Hide map" }).first().click();
    await expect.poll(() => mapCount(reader.client)).toBe(0);
    const share = await writer.client.rpc("set_map_visibility", {
      p_map_id: mapId,
      p_visibility: "public",
    });
    expect(share.error?.message).toContain("hidden after a report");

    await page.getByRole("button", { name: "Closed", exact: true }).click();
    await page.getByRole("button", { name: "Restore map" }).first().click();
    await expect
      .poll(
        async () =>
          (
            await writer.client.rpc("set_map_visibility", {
              p_map_id: mapId,
              p_visibility: "public",
            })
          ).error,
      )
      .toBeNull();
    expect(await mapCount(reader.client)).toBe(1);
  });

  test("a suspended account cannot comment, and others cannot see reports", async () => {
    rows(
      await moderator.client.rpc("suspend_account", { p_user_id: reader.id }),
    );
    const comment = await reader.client.from("pin_comments").insert({
      pin_id: pinId,
      map_id: mapId,
      body: "Not allowed",
      author_display_name: reader.name,
      author_user_id: reader.id,
    });
    expect(comment.error).not.toBeNull();
    const reports = await writer.client.rpc("list_content_reports");
    expect(reports.error?.message).toBe("Only admins can read reports");
    rows(
      await moderator.client.rpc("unsuspend_account", { p_user_id: reader.id }),
    );
  });
});
