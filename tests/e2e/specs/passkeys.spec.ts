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
