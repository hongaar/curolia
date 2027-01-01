import type { Page } from "@playwright/test";

import { mapUrlWithCamera, seed } from "../fixtures/seed.ts";
import { expect, test } from "../fixtures/test.ts";
import { MapPage } from "../pages/map-page.ts";

function handle(page: Page) {
  return page.getByRole("button", { name: "Timeline" });
}

test.describe("timeline panel below the map", () => {
  test("has no handle when the feature is turned off", async ({ page }) => {
    await page.goto(`${mapUrlWithCamera()}&feature=timelineView:off`);
    await new MapPage(page).waitForMapReady();
    await expect(handle(page)).toHaveCount(0);
  });

  test("has no handle on a map without dates", async ({ page }) => {
    await page.goto(seed.secondaryMapUrl);
    await new MapPage(page).waitForMapReady();
    await expect(handle(page)).toHaveCount(0);
  });

  test("expands from its handle, opens a pin and collapses", async ({
    page,
  }) => {
    const map = new MapPage(page);
    await page.goto(mapUrlWithCamera());
    await map.waitForMapReady();

    const timeline = page.getByRole("region", { name: "Timeline" });
    const mapHost = page.locator("[data-curolia-pin-map]");
    await expect(handle(page)).toHaveAttribute("aria-expanded", "false");
    await expect(timeline).toHaveCount(0);
    const fullHeight = (await mapHost.boundingBox())!.height;

    await handle(page).click();
    await expect(timeline).toBeVisible();
    // The map ends where the timeline starts, once it has slid in.
    await expect
      .poll(async () => {
        const mapBox = (await mapHost.boundingBox())!;
        const timelineBox = (await timeline.boundingBox())!;
        return Math.round(timelineBox.y - (mapBox.y + mapBox.height));
      })
      .toBe(1);

    // The browser remembers that it is open.
    await page.reload();
    await map.waitForMapReady();
    await expect(handle(page)).toHaveAttribute("aria-expanded", "true");
    await expect(timeline).toBeVisible();

    const entry = page.locator(`[data-timeline-pin-id="${seed.targetPinId}"]`);
    await entry.getByRole("button").click();
    await expect(page).toHaveURL(new RegExp(`pin=${seed.targetPinSlug}`));
    await expect(entry).toHaveAttribute("data-active", "true");

    await page.keyboard.press("Escape");
    await expect(page).not.toHaveURL(/pin=/);
    await handle(page).click();
    await expect(timeline).toHaveCount(0);
    await expect
      .poll(async () => (await mapHost.boundingBox())!.height)
      .toBe(fullHeight);

    await page.reload();
    await map.waitForMapReady();
    await expect(handle(page)).toHaveAttribute("aria-expanded", "false");
  });
});
