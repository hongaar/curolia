import type { Locator, Page } from "@playwright/test";

import { authAvailable, authFile } from "../fixtures/auth.ts";
import { seed } from "../fixtures/seed.ts";
import { expect, test } from "../fixtures/test.ts";

/** How bright an element's color is, from 0 (black) to 255 (white), as the browser paints it. */
async function inkBrightness(element: Locator) {
  return element.evaluate((node) => {
    const canvas = document.createElement("canvas");
    const context = canvas.getContext("2d")!;
    context.fillStyle = getComputedStyle(node).color;
    context.fillRect(0, 0, 1, 1);
    const [red, green, blue] = context.getImageData(0, 0, 1, 1).data;
    return (red! + green! + blue!) / 3;
  });
}

async function edges(page: Page, element: Locator) {
  const box = await element.boundingBox();
  if (!box) throw new Error("Element has no box");
  const { width, height } = page.viewportSize()!;
  return {
    left: box.x,
    right: width - box.x - box.width,
    bottom: height - box.y - box.height,
  };
}

test.describe("phone toolbar on the map", () => {
  test.beforeEach(({ page: _page }, testInfo) => {
    if (!authAvailable()) test.skip();
    test.skip(testInfo.project.name !== "mobile-chromium", "phone layout only");
  });
  test.use({ storageState: authFile });

  for (const theme of ["light", "dark"] as const) {
    test(`the settings gear stands out from the map in the ${theme} theme`, async ({
      page,
    }) => {
      await page.emulateMedia({ colorScheme: theme });
      const gear = page.getByRole("button", { name: "Map settings" });
      const expectInk = (ink: "dark" | "light") =>
        ink === "dark"
          ? expect.poll(() => inkBrightness(gear)).toBeLessThan(80)
          : expect.poll(() => inkBrightness(gear)).toBeGreaterThan(200);

      // A street map is light and a satellite map dark, whatever the theme.
      await page.goto(`/${seed.profileSlug}/${seed.mapSlug}/map`);
      await expectInk("dark");
      await page.goto(`/${seed.profileSlug}/${seed.secondaryMapSlug}/map`);
      await expectInk("light");
      // The gallery has the theme's background.
      await page.goto(`/${seed.profileSlug}/${seed.mapSlug}/gallery`);
      await expectInk(theme === "light" ? "dark" : "light");
    });
  }

  test("unread notifications are counted in the account menu", async ({
    page,
  }) => {
    await page.route(/\/rest\/v1\/notifications\?.*read_at=is\.null/, (route) =>
      route.fulfill({
        status: 200,
        headers: {
          "access-control-allow-origin": "*",
          "access-control-expose-headers": "content-range",
          "content-range": "*/3",
        },
      }),
    );
    await page.goto(`/${seed.profileSlug}/${seed.mapSlug}/map`);

    await page
      .getByRole("button", { name: "Account menu, 3 unread notifications" })
      .click();
    await expect(
      page.getByRole("button", { name: /^Notifications/ }),
    ).toHaveCount(0);
    await page.getByRole("menuitem", { name: /^Notifications/ }).click();
    await expect(page).toHaveURL(/\/notifications$/);
  });

  test("the account menu has the app's items in the app's order", async ({
    page,
  }) => {
    await page.goto(`/${seed.profileSlug}/${seed.mapSlug}/map`);
    await page.getByRole("button", { name: /^Account menu/ }).click();
    await expect(page.getByRole("menuitem")).toHaveText([
      "Profile",
      /^Notifications/,
      "Settings",
      "Plugins",
      "What's new",
      "About",
      "Sign out",
    ]);
    await page.getByRole("menuitem", { name: "What's new" }).click();
    await expect(page).toHaveURL(/\/whats-new$/);
  });

  test("the bottom controls are as far from the bottom as from the sides", async ({
    page,
  }) => {
    for (const view of ["map", "blog", "gallery"]) {
      await page.goto(`/${seed.profileSlug}/${seed.mapSlug}/${view}`);
      const search = page.getByRole("button", { name: "Search" });
      await expect(search).toBeVisible();
      const { left, bottom } = await edges(page, search);
      // A border may add a pixel.
      expect(Math.abs(bottom - left)).toBeLessThan(2);
      const switcher = page.getByRole("navigation", { name: "Map view" });
      const switcherBottom = (await edges(page, switcher)).bottom;
      expect(Math.abs(switcherBottom - left)).toBeLessThan(2);
    }
    await page.goto(`/${seed.profileSlug}/${seed.mapSlug}/map`);
    const locate = page.getByRole("button", { name: /location/i });
    await expect(locate).toBeVisible();
    const corner = await edges(page, locate);
    expect(Math.abs(corner.bottom - corner.right)).toBeLessThan(2);
  });
});
