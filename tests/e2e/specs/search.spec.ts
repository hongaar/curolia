import type { Page } from "@playwright/test";

import { authAvailable, authFile } from "../fixtures/auth.ts";
import { expect, test } from "../fixtures/test.ts";
import { seed } from "../fixtures/seed.ts";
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
      "phones open search from a button",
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

  test("shortcuts switch the map view and open map settings", async ({
    page,
    consoleErrors,
  }, testInfo) => {
    test.skip(
      testInfo.project.name !== "desktop-chromium",
      "keyboard shortcuts",
    );

    await stubGeocoder(page);
    const map = new MapPage(page);
    const search = new SearchPanel(page);
    await map.gotoMap();
    const mapPath = `/${seed.profileSlug}/${seed.mapSlug}`;
    const expectPath = (path: string) =>
      expect
        .poll(() => new URL(page.url()).pathname, { timeout: 15_000 })
        .toBe(path);

    await page.keyboard.press("Control+Alt+Digit2");
    await expectPath(`${mapPath}/blog`);
    await page.keyboard.press("Control+Alt+Digit3");
    await expectPath(`${mapPath}/gallery`);

    // A place picked in search must not send the shortcut back to the old view.
    await search.open();
    await search.searchAndPickPlace(PLACE.name);
    await expect(page.getByRole("button", { name: "Add pin" })).toBeVisible();
    await expect(
      page.getByRole("combobox", { name: /^Search maps/ }),
    ).toBeVisible();
    await page.evaluate(() => (document.activeElement as HTMLElement)?.blur());
    await page.keyboard.press("Control+Alt+Digit1");
    await expectPath(`${mapPath}/map`);

    await page.keyboard.press("Control+Shift+Comma");
    await expectPath(`${mapPath}/settings`);

    expect(consoleErrors).toEqual([]);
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
        "phones open search from a button",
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

  test("phone search button finds a place and adds a pin", async ({
    page,
    consoleErrors,
    perfReset,
    perfSnapshot,
    recordFlowMetric,
  }, testInfo) => {
    test.skip(testInfo.project.name !== "mobile-chromium", "phone layout only");

    await stubGeocoder(page);
    const map = new MapPage(page);
    const search = new SearchPanel(page);
    await map.gotoTargetPinView();
    await map.resetPerfAfterSettle(perfReset);

    const trigger = page.getByRole("button", { name: "Search", exact: true });
    const field = page.getByRole("combobox", { name: /^Search maps/ });
    await expect(field).toBeHidden();

    const start = Date.now();
    await trigger.click();
    await expect(field).toBeFocused();
    await expect(trigger).toHaveCount(0);

    await page.getByRole("button", { name: "Close search" }).click();
    await expect(field).toBeHidden();

    await trigger.click();
    await page.touchscreen.tap(200, 650);
    await expect(field).toBeHidden();

    await trigger.click();
    await search.searchAndPickPlace(PLACE.name);
    const addPin = page.getByRole("button", { name: "Add pin" });
    await expect(addPin).toBeVisible();
    await expect(field).not.toBeFocused();
    const wallMs = Date.now() - start;

    await addPin.click();
    const title = page.getByLabel("Title", { exact: true });
    await expect(title).toHaveValue(PLACE.name, { timeout: 15_000 });
    await expect(field).toBeHidden();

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
});
