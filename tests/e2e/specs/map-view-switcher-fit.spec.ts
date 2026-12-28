import type { Page } from "@playwright/test";

import { authAvailable, authFile } from "../fixtures/auth.ts";
import { expect, test } from "../fixtures/test.ts";
import { MapPage } from "../pages/map-page.ts";

const LONG_MAP_NAME = "Tenerife & La Gomera 2026";

/** Pixels cut off from the view switcher, the map name pill and their row. */
async function clippedPixels(page: Page) {
  return page.evaluate((name) => {
    const switcher = document.querySelector('nav[aria-label="Map view"]');
    const row = switcher?.parentElement;
    const picker = row?.firstElementChild;
    const label = [...(picker?.querySelectorAll("span") ?? [])].find(
      (span) => span.childElementCount === 0 && !span.closest("[aria-hidden]"),
    );
    if (!switcher || !row || !picker || !label) return null;
    label.textContent = name;
    // Measure the settled layout, not the label transition.
    for (const animation of document.getAnimations()) {
      if (animation instanceof CSSTransition) animation.finish();
    }
    return {
      switcher: switcher.scrollWidth - switcher.clientWidth,
      picker: picker.scrollWidth - picker.clientWidth,
      row: row.scrollWidth - row.clientWidth,
    };
  }, LONG_MAP_NAME);
}

async function expectSwitcherFits(page: Page): Promise<void> {
  await new MapPage(page).gotoViewTargetPinView("blog");
  await page
    .getByRole("navigation", { name: "Map view" })
    .waitFor({ state: "visible" });

  const clipped: string[] = [];
  // Covers every desktop layout: icon-only map picker, icon-only views, labels.
  for (let width = 780; width <= 2300; width += 40) {
    await page.setViewportSize({ width, height: 800 });
    // Let the container queries restyle (and start transitions) first.
    await page.evaluate(
      () =>
        new Promise<void>((resolve) =>
          requestAnimationFrame(() => requestAnimationFrame(() => resolve())),
        ),
    );
    const result = await clippedPixels(page);
    expect(result).not.toBeNull();
    if (Object.values(result!).some((pixels) => pixels > 1)) {
      clipped.push(`${width}px: ${JSON.stringify(result)}`);
    }
  }
  expect(clipped).toEqual([]);
}

test.describe("map view switcher beside a long map name @smoke", () => {
  test.beforeEach(({}, testInfo) => {
    test.skip(
      testInfo.project.name !== "desktop-chromium",
      "desktop map toolbar only",
    );
  });

  test("shows every view button to visitors at any width", async ({ page }) => {
    await expectSwitcherFits(page);
  });

  test.describe("signed in", () => {
    test.use({ storageState: authFile });

    test("shows every view button to the owner at any width", async ({
      page,
    }) => {
      test.skip(!authAvailable(), "needs the seeded user");
      await expectSwitcherFits(page);
      await expect(
        page.getByRole("button", { name: "Map settings" }),
      ).toBeVisible();
    });
  });
});
