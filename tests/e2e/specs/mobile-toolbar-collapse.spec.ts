import type { Page } from "@playwright/test";

import { authAvailable, authFile } from "../fixtures/auth.ts";
import { seed } from "../fixtures/seed.ts";
import { expect, test } from "../fixtures/test.ts";

/** Scrolls the page element that holds the pin list. */
async function scrollList(page: Page, view: string, delta: number) {
  await page
    .locator(`[data-${view}-pin-id]`)
    .first()
    .evaluate((node, by) => {
      let el = node.parentElement;
      while (el && getComputedStyle(el).overflowY !== "auto")
        el = el.parentElement;
      el?.scrollBy(0, by);
    }, delta);
}

test.describe("phone toolbar on blog and gallery", () => {
  test.beforeEach(() => {
    if (!authAvailable()) test.skip();
  });
  test.use({ storageState: authFile });

  for (const view of ["blog", "gallery"] as const) {
    test(`${view} collapses to the logo, which opens it before going home`, async ({
      page,
      consoleErrors,
    }, testInfo) => {
      test.skip(
        testInfo.project.name !== "mobile-chromium",
        "phone layout only",
      );
      await page.goto(`/${seed.profileSlug}/${seed.mapSlug}/${view}`);
      await page.locator(`[data-${view}-pin-id]`).first().waitFor();

      const picker = page.getByRole("button", { name: "Select map" });
      const account = page.getByRole("button", { name: "Account menu" });
      const notifications = page.getByRole("button", {
        name: /^Notifications/,
      });
      const collapsedLogo = page.getByRole("link", { name: "Show toolbar" });
      const homeLogo = page.getByRole("link", { name: "Curolia", exact: true });
      const expectOpen = async () => {
        await expect(homeLogo).toBeVisible();
        for (const control of [picker, account, notifications])
          await expect(control).toBeVisible();
      };
      const expectCollapsed = async () => {
        await expect(collapsedLogo).toBeVisible();
        for (const control of [picker, account, notifications])
          await expect(control).toBeHidden();
      };

      await expectOpen();
      await scrollList(page, view, 400);
      await expectCollapsed();

      // The edge of the quarter circle counts as the logo too.
      await page.touchscreen.tap(66, 14);
      await expectOpen();
      expect(new URL(page.url()).pathname).toMatch(new RegExp(`/${view}$`));

      await scrollList(page, view, 200);
      await expectCollapsed();
      await scrollList(page, view, -10_000);
      await expectOpen();

      await scrollList(page, view, 400);
      await collapsedLogo.click();
      await homeLogo.click();
      await expect(page).toHaveURL(
        new RegExp(`/${seed.profileSlug}/${seed.mapSlug}/map`),
      );
      await expect(picker).toBeVisible();

      expect(consoleErrors).toEqual([]);
    });
  }
});
