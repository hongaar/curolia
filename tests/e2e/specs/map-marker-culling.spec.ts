import { seed, targetPinCamera } from "../fixtures/seed.ts";
import { expect, test } from "../fixtures/test.ts";
import { MapPage } from "../pages/map-page.ts";

/** Zoomed in on the target pin, only a handful of the 750 seeded pins are near. */
const MAX_NEARBY_MARKERS = 40;

test.describe("map marker culling", () => {
  test("only pins near the view are mounted while the map moves", async ({
    page,
  }, testInfo) => {
    test.skip(testInfo.project.name !== "desktop-chromium", "mouse gestures");

    const map = new MapPage(page);
    await map.gotoTargetPinView();

    await page.evaluate(() => {
      const root = document.querySelector("[data-curolia-pin-map]")!;
      const peak = () => root.querySelectorAll("[data-pin-id]").length;
      const state = { max: peak() };
      new MutationObserver(() => {
        state.max = Math.max(state.max, peak());
      }).observe(root, { childList: true, subtree: true });
      Object.assign(window, { __markerPeak: state });
    });
    const markerPeak = () =>
      page.evaluate(
        () =>
          (window as unknown as { __markerPeak: { max: number } }).__markerPeak
            .max,
      );

    await map.panMap(200, 80);
    await map.panMap(-200, -80);
    expect(await markerPeak()).toBeGreaterThan(0);
    expect(await markerPeak()).toBeLessThan(MAX_NEARBY_MARKERS);

    await map.clickPinByTitle("E2E Target Pin");
    await expect(page).toHaveURL(new RegExp(`pin=${seed.targetPinSlug}`));
    await map.waitForMapStable();
    expect(await markerPeak()).toBeLessThan(MAX_NEARBY_MARKERS);
  });

  test("pins that come into view are mounted after a pan", async ({
    page,
  }, testInfo) => {
    test.skip(testInfo.project.name !== "desktop-chromium", "mouse gestures");

    // Start two screens east of the target pin, outside the mounted margin.
    const camera = targetPinCamera();
    const degreesPerPx = 360 / (512 * 2 ** camera.zoom);
    const params = new URLSearchParams({
      lat: String(camera.lat),
      lng: String(camera.lng + 1500 * degreesPerPx),
      zoom: String(camera.zoom),
    });
    const map = new MapPage(page);
    await page.goto(`${seed.mapUrl}?${params.toString()}`);
    await map.waitForMapReady();
    await expect(map.pinMarker(seed.targetPinId)).toHaveCount(0);

    for (let i = 0; i < 3; i += 1) await map.panMap(500, 0);
    await expect(map.pinMarker(seed.targetPinId)).toHaveCount(1);
  });
});
