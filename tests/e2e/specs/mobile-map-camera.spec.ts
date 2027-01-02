import type { Locator, Page } from "@playwright/test";

import { mapUrlWithCameraAt, seed } from "../fixtures/seed.ts";
import { expect, test } from "../fixtures/test.ts";
import { MapPage } from "../pages/map-page.ts";

const PAIRED_PIN_ID = "a0000000-0000-4000-8000-000000000201";
/** Far enough apart that filling the screen with the pair is tempting. */
const PAIR_LAT_OFFSET = 0.01;

async function rect(locator: Locator) {
  const box = await locator.boundingBox();
  if (!box) throw new Error("Element has no box");
  return { ...box, bottom: box.y + box.height, middle: box.y + box.height / 2 };
}

/** Bottom edge of the floating menu at the top of the map. */
async function topMenuBottom(page: Page) {
  return (await rect(page.getByRole("banner"))).bottom;
}

async function dragSheet(page: Page, sheet: Locator, deltaY: number) {
  const { x, y, width } = await rect(sheet);
  const startX = x + width / 2;
  const startY = y + 14;
  await page.mouse.move(startX, startY);
  await page.mouse.down();
  await page.mouse.move(startX, startY + deltaY, { steps: 6 });
  await page.mouse.up();
}

/**
 * A swipe with a finger, sent through the browser's own touch handling, so
 * that the browser gets its chance to scroll or pull to refresh instead.
 */
async function swipe(page: Page, fromY: number, toY: number) {
  const session = await page.context().newCDPSession(page);
  const x = page.viewportSize()!.width / 2;
  const steps = 8;
  await session.send("Input.dispatchTouchEvent", {
    type: "touchStart",
    touchPoints: [{ x, y: fromY }],
  });
  for (let step = 1; step <= steps; step += 1) {
    await session.send("Input.dispatchTouchEvent", {
      type: "touchMove",
      touchPoints: [{ x, y: fromY + ((toY - fromY) * step) / steps }],
    });
    await page.waitForTimeout(16);
  }
  await session.send("Input.dispatchTouchEvent", {
    type: "touchEnd",
    touchPoints: [],
  });
  await session.detach();
}

test.describe("mobile map camera", () => {
  test.beforeEach(({ page: _page }, testInfo) => {
    test.skip(
      testInfo.project.name !== "mobile-chromium",
      "mobile layout only",
    );
  });

  test("pin sheet opens halfway and keeps the pin in view", async ({
    page,
  }) => {
    const map = new MapPage(page);
    await map.gotoTargetPinView();
    await map.clickPinByTitle("E2E Target Pin");
    const sheet = map.bottomSheet();
    const marker = map.pinMarker(seed.targetPinId);
    const viewportHeight = page.viewportSize()!.height;

    const expectSheetShare = (share: number) =>
      expect
        .poll(async () => (await rect(sheet)).y / viewportHeight, {
          timeout: 10_000,
        })
        .toBeCloseTo(1 - share, 2);
    const expectPinBetweenMenuAndSheet = async () => {
      await map.waitForMapStable();
      const pin = await rect(marker);
      expect(pin.y).toBeGreaterThan(await topMenuBottom(page));
      expect(pin.bottom).toBeLessThan((await rect(sheet)).y);
    };

    await expectSheetShare(1 / 2);
    await expectPinBetweenMenuAndSheet();

    await dragSheet(page, sheet, -80);
    await expectSheetShare(1);

    await dragSheet(page, sheet, 80);
    await expectSheetShare(1 / 2);
    await expectPinBetweenMenuAndSheet();

    await dragSheet(page, sheet, 260);
    await expect(sheet).toHaveCount(0);
  });

  test("full-screen sheet stays clear of the status bar", async ({ page }) => {
    const statusBarHeight = 40;
    const cdp = await page.context().newCDPSession(page);
    const setStatusBar = (top: number) =>
      cdp.send("Emulation.setSafeAreaInsetsOverride", {
        insets: { top, topMax: top },
      });
    await setStatusBar(statusBarHeight);

    const map = new MapPage(page);
    await map.gotoTargetPinView();
    await map.clickPinByTitle("E2E Target Pin");
    const sheet = map.bottomSheet();
    const close = page.getByRole("button", { name: "Close pin details" });
    const closeOffset = async () =>
      (await rect(close)).y - (await rect(sheet)).y;
    const sheetTop = async () => (await rect(sheet)).y;

    const viewportHeight = page.viewportSize()!.height;
    await expect.poll(sheetTop).toBeCloseTo(viewportHeight / 2, 0);
    const offsetWithoutStatusBar = await closeOffset();

    await dragSheet(page, sheet, -80);
    await expect.poll(sheetTop).toBeCloseTo(0, 0);
    await expect
      .poll(closeOffset)
      .toBeCloseTo(offsetWithoutStatusBar + statusBarHeight, 0);

    // Mobile browsers draw below the status bar, so nothing moves there.
    await setStatusBar(0);
    await expect.poll(closeOffset).toBeCloseTo(offsetWithoutStatusBar, 0);
  });

  test("a swipe down on the pin's content shrinks and closes the sheet", async ({
    page,
  }) => {
    const map = new MapPage(page);
    await map.gotoTargetPinView();
    await map.clickPinByTitle("E2E Target Pin");
    const sheet = map.bottomSheet();
    const sheetTop = async () => (await rect(sheet)).y;
    const viewportHeight = page.viewportSize()!.height;
    await expect.poll(sheetTop).toBeCloseTo(viewportHeight / 2, 0);

    await dragSheet(page, sheet, -80);
    await expect.poll(sheetTop).toBeCloseTo(0, 0);

    // Well below the handle, on the pin's content.
    await swipe(page, viewportHeight * 0.4, viewportHeight * 0.4 + 120);
    await expect.poll(sheetTop).toBeCloseTo(viewportHeight / 2, 0);

    await swipe(page, viewportHeight * 0.7, viewportHeight * 0.7 + 240);
    await expect(sheet).toBeHidden();
  });

  test("tapping a group keeps its pins clear of the edges", async ({
    page,
  }) => {
    // Replace the dense seeded map with two pins that share one marker.
    await page.route("**/rest/v1/**", async (route) => {
      if (route.request().method() === "OPTIONS") return route.fallback();
      const response = await route.fetch();
      const body: unknown = await response.json().catch(() => null);
      const target = Array.isArray(body)
        ? body.find((row) => row?.id === seed.targetPinId)
        : undefined;
      const paired = Array.isArray(body)
        ? body.find((row) => row?.id === PAIRED_PIN_ID)
        : undefined;
      if (!target || !paired) return route.fulfill({ response });
      const lat = target.lat + PAIR_LAT_OFFSET;
      return route.fulfill({
        response,
        json: [target, { ...paired, lat, lng: target.lng }],
      });
    });

    const map = new MapPage(page);
    await page.goto(
      mapUrlWithCameraAt(seed, {
        lat: seed.mapCenter.lat + 0.01,
        lng: seed.mapCenter.lng + 0.01,
        zoom: 9,
      }),
    );
    await map.waitForMapReady();
    await page.getByRole("button", { name: /^2 overlapping pins/ }).click();
    await expect(
      page.getByRole("button", { name: "E2E Target Pin" }),
    ).toBeVisible();
    await map.waitForMapStable();

    const upper = await rect(map.pinMarker(PAIRED_PIN_ID));
    const lower = await rect(map.pinMarker(seed.targetPinId));
    const viewportHeight = page.viewportSize()!.height;
    // Both pins sit in the middle part of the map, clearly separated.
    expect(upper.middle).toBeGreaterThan((await topMenuBottom(page)) + 80);
    expect(lower.middle).toBeLessThan(viewportHeight - 160);
    expect(lower.middle - upper.middle).toBeGreaterThan(150);
  });
});
