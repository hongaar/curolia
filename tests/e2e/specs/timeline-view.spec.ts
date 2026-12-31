import { seed } from "../fixtures/seed.ts";
import { expect, test } from "../fixtures/test.ts";
import { MapPage } from "../pages/map-page.ts";

const timelineUrl = seed.mapUrl.replace(/\/map\/?$/, "/timeline");

test.describe("timeline view (experiment)", () => {
  test("does not exist while the feature is off", async ({ page }) => {
    await page.goto(timelineUrl);
    await expect(page).toHaveURL(/\/map(\?|$)/);
    await expect(page.getByRole("link", { name: "Timeline" })).toHaveCount(0);
  });

  test("shows the map above the pins and opens a pin", async ({ page }) => {
    await page.goto(`${timelineUrl}?feature=timelineView:on`);
    await new MapPage(page).waitForMapReady();

    const timeline = page.getByRole("region", { name: "Timeline" });
    await expect(timeline).toBeVisible();
    const mapBox = await page.locator("[data-curolia-pin-map]").boundingBox();
    const timelineBox = await timeline.boundingBox();
    expect(mapBox!.y + mapBox!.height).toBeLessThanOrEqual(timelineBox!.y);

    const entry = page.locator(`[data-timeline-pin-id="${seed.targetPinId}"]`);
    await entry.getByRole("button").click();
    await expect(page).toHaveURL(new RegExp(`pin=${seed.targetPinSlug}`));
    await expect(entry).toHaveAttribute("data-active", "true");
  });
});
