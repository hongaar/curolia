import type { Page } from "@playwright/test";

import { authAvailable, authFile } from "../fixtures/auth.ts";
import { mapUrlWithCamera, seed } from "../fixtures/seed.ts";
import { expect, test } from "../fixtures/test.ts";
import { MapPage } from "../pages/map-page.ts";

async function openProfileFromMenu(page: Page) {
  await page.getByRole("button", { name: "Account menu" }).click();
  await page.getByRole("menuitem", { name: "Profile" }).click();
}

test.describe("profile link in the account menu", () => {
  test.beforeEach(({}, testInfo) => {
    if (!authAvailable()) test.skip();
    test.skip(
      testInfo.project.name !== "desktop-chromium",
      "phones show a back button instead of the menu on these pages",
    );
  });
  test.use({ storageState: authFile });

  test("goes to the person's own page after the map settings", async ({
    page,
  }) => {
    const isProfileRead = /\/rest\/v1\/profiles\?/;
    const firstRead = page.waitForResponse(isProfileRead);
    await page.goto(mapUrlWithCamera());
    await new MapPage(page).waitForMapReady();
    await firstRead;

    // The map settings read the profile again once it is a minute old.
    await page.evaluate(() => {
      const now = Date.now;
      Date.now = () => now() + 60_000;
    });
    const secondRead = page.waitForResponse(isProfileRead);
    await page.getByRole("button", { name: "Map settings" }).click();
    await secondRead;

    await openProfileFromMenu(page);
    await expect(page).toHaveURL(new RegExp(`/${seed.profileSlug}$`));
  });

  test("goes there too when clicked before the profile has loaded", async ({
    page,
  }) => {
    await page.route(/\/rest\/v1\/profiles\?/, async (route) => {
      await new Promise((resolve) => setTimeout(resolve, 2_000));
      await route.continue();
    });
    await page.goto("/settings");

    await openProfileFromMenu(page);
    await expect(page).toHaveURL(new RegExp(`/${seed.profileSlug}$`));
  });
});
