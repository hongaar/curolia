import type { Page } from "@playwright/test";

import { authAvailable, authFile } from "../fixtures/auth.ts";
import { expect, test } from "../fixtures/test.ts";
import { finishFlow } from "../lib/finish-flow.ts";
import { MapPage, SearchPanel } from "../pages/map-page.ts";

const PLACE = { name: "E2E Lighthouse", lng: 4.31, lat: 52.11 };

/** Answers place search and reverse geocoding without the public geocoder. */
async function stubGeocoder(page: Page): Promise<void> {
  await page.route("https://photon.komoot.io/**", (route) =>
    route.fulfill({
      json: {
        type: "FeatureCollection",
        features: [
          {
            type: "Feature",
            geometry: {
              type: "Point",
              coordinates: [PLACE.lng, PLACE.lat],
            },
            properties: {
              osm_id: 1,
              osm_type: "N",
              name: PLACE.name,
              city: "The Hague",
              country: "Netherlands",
            },
          },
        ],
      },
    }),
  );
}

test.describe("search @smoke", () => {
  test.beforeEach(() => {
    if (!authAvailable()) test.skip();
  });
  test.use({ storageState: authFile });

  test("cmd+k pin search navigates to map with pin", async ({
    page,
    consoleErrors,
    perfReset,
    perfSnapshot,
    recordFlowMetric,
  }, testInfo) => {
    test.skip(
      testInfo.project.name !== "desktop-chromium",
      "toolbar search is hidden below 40rem viewport",
    );

    await stubGeocoder(page);
    const map = new MapPage(page);
    const search = new SearchPanel(page);
    await map.gotoMap();
    await map.resetPerfAfterSettle(perfReset);

    const start = Date.now();
    await search.open();
    await search.searchAndPickPin("E2E Target");
    await expect(page).toHaveURL(/pin=/, { timeout: 15_000 });
    const wallMs = Date.now() - start;

    const snapshot = await perfSnapshot();
    await finishFlow("search", {
      consoleErrors,
      snapshot,
      timings: { "search-pick": wallMs },
      recordFlowMetric,
    });
  });

  for (const view of ["blog", "gallery"] as const) {
    test(`place search in ${view} view adds a pin without leaving it`, async ({
      page,
      consoleErrors,
      perfReset,
      perfSnapshot,
      recordFlowMetric,
    }, testInfo) => {
      test.skip(
        testInfo.project.name !== "desktop-chromium",
        "toolbar search is hidden below 40rem viewport",
      );

      await stubGeocoder(page);
      const map = new MapPage(page);
      const search = new SearchPanel(page);
      await map.gotoViewTargetPinView(view);
      await map.resetPerfAfterSettle(perfReset);

      const start = Date.now();
      await search.open();
      await search.searchAndPickPlace(PLACE.name);
      await expect(page.getByRole("button", { name: "Add pin" })).toBeVisible();
      const wallMs = Date.now() - start;

      // The map beside the panel moves to the place; the view stays.
      await expect
        .poll(() => new URL(page.url()).searchParams.get("lat"), {
          timeout: 15_000,
        })
        .toMatch(/^52\.1/);
      expect(new URL(page.url()).pathname).toMatch(new RegExp(`/${view}$`));

      await page.getByRole("button", { name: "Add pin" }).click();
      const title = page.getByLabel("Title", { exact: true });
      await expect(title).toHaveValue(PLACE.name, { timeout: 15_000 });
      expect(new URL(page.url()).pathname).toMatch(new RegExp(`/${view}$`));

      await expect(page.locator("#curolia-search-listbox")).toHaveCount(0);

      // Leave the seeded map as it was.
      await page.getByRole("button", { name: "Delete", exact: true }).click();
      await expect(title).toHaveCount(0);

      const snapshot = await perfSnapshot();
      await finishFlow("search-place", {
        consoleErrors,
        snapshot,
        timings: { "search-place-pick": wallMs },
        recordFlowMetric,
      });
    });
  }
});
