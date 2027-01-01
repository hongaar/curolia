import { createClient } from "@supabase/supabase-js";

import { expect, test } from "../fixtures/test.ts";

// An account of its own: a new password signs out every other session of the account.
test.use({ storageState: { cookies: [], origins: [] } });

const password = "E2e-first-password-1";
const newPassword = "E2e-second-password-2";

test("change the password in the settings", async ({ page }, testInfo) => {
  const url = process.env.SUPABASE_URL?.trim();
  const key = process.env.SUPABASE_SECRET_KEY?.trim();
  if (!url || !key) throw new Error("Missing SUPABASE_URL or SECRET_KEY");
  const { admin } = createClient(url, key, {
    auth: { persistSession: false },
  }).auth;
  const email = `e2e-password-${testInfo.project.name}-${Date.now()}@example.com`;
  const created = await admin.createUser({
    email,
    password,
    email_confirm: true,
  });
  expect(created.error).toBeNull();

  async function signIn(withPassword: string) {
    await page.goto("/login?next=/settings");
    await page.locator("#email").fill(email);
    await page.locator("#password").fill(withPassword);
    await page.getByRole("button", { name: "Sign in", exact: true }).click();
  }

  try {
    await signIn(password);
    // The welcome tour of a new account lies over the page.
    await page.getByRole("button", { name: "Skip" }).click();
    const change = page.getByRole("button", { name: "Change password" });
    await expect(page.getByLabel("Current password")).toBeHidden();
    await change.click();
    await page.getByLabel("Current password").fill(password);
    await page.getByLabel("New password", { exact: true }).fill(newPassword);
    await page.getByLabel("Confirm new password").fill("something else");
    const save = page.getByRole("button", { name: "Save new password" });
    await save.click();
    await expect(page.getByText("Passwords do not match.")).toBeVisible();

    await page.getByLabel("Confirm new password").fill(newPassword);
    await save.click();
    await expect(page.getByText(/^Password changed\./)).toBeVisible();
    await expect(page.getByLabel("Current password")).toBeHidden();

    await page.evaluate(() => localStorage.clear());
    await signIn(newPassword);
    await expect(change).toBeVisible({ timeout: 30_000 });
  } finally {
    await admin.deleteUser(created.data.user!.id);
  }
});
