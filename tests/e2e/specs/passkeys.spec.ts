import { authAvailable } from "../fixtures/auth.ts";
import { seed } from "../fixtures/seed.ts";
import { expect, test } from "../fixtures/test.ts";

test("add a passkey, sign in with it and remove it", async ({
  page,
  baseURL,
  consoleErrors,
}) => {
  test.skip(!authAvailable(), "E2E user not seeded");
  // Browsers refuse passkeys on an IP address.
  const origin = baseURL!.replace("127.0.0.1", "localhost");

  const cdp = await page.context().newCDPSession(page);
  await cdp.send("WebAuthn.enable");
  await cdp.send("WebAuthn.addVirtualAuthenticator", {
    options: {
      protocol: "ctap2",
      transport: "internal",
      hasResidentKey: true,
      hasUserVerification: true,
      isUserVerified: true,
      automaticPresenceSimulation: true,
    },
  });
  page.on("dialog", (dialog) => void dialog.accept());

  await page.goto(`${origin}/login?next=/settings`);
  await page.locator("#email").fill(seed.userEmail);
  await page.locator("#password").fill(seed.userPassword);
  await page.getByRole("button", { name: "Sign in" }).click();

  await expect(page.getByText("No passkeys yet.")).toBeVisible({
    timeout: 30_000,
  });
  await page.getByRole("button", { name: "Add a passkey" }).click();
  await expect(page.getByText(/^added .* never used$/)).toBeVisible();

  // Forget the session, as on a new visit; the authenticator keeps the passkey.
  await page.evaluate(() => localStorage.clear());
  await page.goto(`${origin}/login?next=/settings`);
  await page.getByRole("button", { name: "Use a passkey" }).click();
  await expect(page.getByText(/^added .* last used /)).toBeVisible({
    timeout: 30_000,
  });

  await page.getByRole("button", { name: "Remove", exact: true }).click();
  await expect(page.getByText("No passkeys yet.")).toBeVisible();
  expect(consoleErrors).toEqual([]);
});

test("a password sign in ends with the question to add a passkey", async ({
  page,
  baseURL,
  consoleErrors,
}) => {
  test.skip(!authAvailable(), "E2E user not seeded");
  const origin = baseURL!.replace("127.0.0.1", "localhost");

  const cdp = await page.context().newCDPSession(page);
  await cdp.send("WebAuthn.enable");
  await cdp.send("WebAuthn.addVirtualAuthenticator", {
    options: {
      protocol: "ctap2",
      transport: "internal",
      hasResidentKey: true,
      hasUserVerification: true,
      isUserVerified: true,
      automaticPresenceSimulation: true,
    },
  });
  page.on("dialog", (dialog) => void dialog.accept());

  async function signIn() {
    await page.goto(`${origin}/login`);
    await page.locator("#email").fill(seed.userEmail);
    await page.locator("#password").fill(seed.userPassword);
    await page.getByRole("button", { name: "Sign in" }).click();
    await page.locator("[data-curolia-pin-map]").waitFor({ timeout: 30_000 });
  }
  const question = page.getByRole("heading", {
    name: "Sign in faster next time",
  });

  await signIn();
  await expect(question).toBeVisible();
  await page.getByRole("button", { name: "Not now" }).click();
  await expect(question).toBeHidden();

  // A later visit in a new tab: signed out, but the browser still knows the answer.
  async function leave(declinedAt?: number) {
    await page.evaluate((at) => {
      const answer = "curolia.passkeyOffer.declined:";
      for (const key of Object.keys(localStorage)) {
        if (!key.startsWith(answer)) localStorage.removeItem(key);
        else if (at !== undefined) {
          localStorage.setItem(key, JSON.stringify({ times: 1, at }));
        }
      }
      sessionStorage.clear();
    }, declinedAt);
  }

  await test.step("not again within 30 days", async () => {
    await leave();
    await signIn();
    // The question comes within a second of the map; give it two.
    await page.waitForTimeout(2_000);
    await expect(question).toBeHidden();
  });

  await test.step("again after 30 days, and then a passkey is added", async () => {
    await leave(Date.now() - 31 * 24 * 60 * 60 * 1000);
    await signIn();
    await expect(question).toBeVisible();
    await page.getByRole("button", { name: "Add a passkey" }).click();
    await expect(page.getByText("Passkey added")).toBeVisible();
    await expect(question).toBeHidden();
  });

  // Leave the shared account as it was.
  await page.goto(`${origin}/settings`);
  await page.getByRole("button", { name: "Remove", exact: true }).click();
  await expect(page.getByText("No passkeys yet.")).toBeVisible();
  expect(consoleErrors).toEqual([]);
});
