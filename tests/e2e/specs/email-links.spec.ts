import { createClient } from "@supabase/supabase-js";

import { expect, test } from "../fixtures/test.ts";

/** The links of the sign-in emails (packages/supabase/supabase/templates). */

test.use({ storageState: { cookies: [], origins: [] } });

const password = "E2e-first-password-1";
const newPassword = "E2e-second-password-2";

function admin() {
  const url = process.env.SUPABASE_URL?.trim();
  const key = process.env.SUPABASE_SECRET_KEY?.trim();
  if (!url || !key) throw new Error("Missing SUPABASE_URL or SECRET_KEY");
  return createClient(url, key, { auth: { persistSession: false } }).auth.admin;
}

test("confirm an email address, then choose a new password", async ({
  page,
  browser,
}, testInfo) => {
  const auth = admin();
  const email = `e2e-links-${testInfo.project.name}-${Date.now()}@example.com`;

  const signUp = await auth.generateLink({ type: "signup", email, password });
  expect(signUp.error).toBeNull();
  const userId = signUp.data.user!.id;

  try {
    const confirmPath = `/confirm-email#token=${signUp.data.properties!.hashed_token}`;

    await test.step("opening the link, as a mail scanner does, does not use it up", async () => {
      const scanner = await browser.newPage();
      await scanner.goto(
        new URL(confirmPath, testInfo.project.use.baseURL).href,
      );
      await expect(
        scanner.getByRole("button", { name: "Confirm email address" }),
      ).toBeVisible();
      await scanner.close();
    });

    await page.goto(confirmPath);
    await expect(page).toHaveURL(/\/confirm-email$/);
    await page.getByRole("button", { name: "Confirm email address" }).click();
    await page.waitForURL((url) => url.pathname !== "/confirm-email");
    const confirmed = await auth.getUserById(userId);
    expect(confirmed.data.user?.email_confirmed_at).toBeTruthy();

    await test.step("a used link says so", async () => {
      await page.evaluate(() => localStorage.clear());
      await page.goto("/login");
      await page.goto(confirmPath);
      await page.getByRole("button", { name: "Confirm email address" }).click();
      await expect(page.getByText(/used before or has expired/)).toBeVisible();
    });

    const recovery = await auth.generateLink({ type: "recovery", email });
    expect(recovery.error).toBeNull();
    await page.goto(
      `/reset-password#token=${recovery.data.properties!.hashed_token}`,
    );
    await page.getByLabel("New password", { exact: true }).fill(newPassword);
    await page.getByLabel("Confirm password").fill(newPassword);
    await page.getByRole("button", { name: "Update password" }).click();
    await page.waitForURL(/\/login/);

    await page.locator("#email").fill(email);
    await page.locator("#password").fill(newPassword);
    await page.getByRole("button", { name: "Sign in", exact: true }).click();
    await page.waitForURL((url) => !url.pathname.startsWith("/login"));
  } finally {
    await auth.deleteUser(userId);
  }
});
