import type { Page } from "@playwright/test";

import { expect, test } from "../fixtures/test.ts";
import { finishFlow } from "../lib/finish-flow.ts";
import { MapPage } from "../pages/map-page.ts";

/** Horizontal extent of the pin markers and the map strip left of the panel. */
async function pinSpread(page: Page, panelItemSelector: string) {
  return page.evaluate((selector) => {
    const mapEl = document.querySelector("[data-curolia-pin-map]");
    let panel = document.querySelector(selector)?.parentElement ?? null;
    while (panel) {
      const { overflowY } = getComputedStyle(panel);
      if (overflowY === "auto" || overflowY === "scroll") break;
      panel = panel.parentElement;
    }
    const centers = [...document.querySelectorAll("[data-pin-id]")].map(
      (marker) => {
        const rect = marker.getBoundingClientRect();
        return rect.left + rect.width / 2;
      },
    );
    if (!mapEl || !panel || centers.length === 0) return null;
    return {
      mapLeft: mapEl.getBoundingClientRect().left,
      panelLeft: panel.getBoundingClientRect().left,
      minX: Math.min(...centers),
      maxX: Math.max(...centers),
    };
  }, panelItemSelector);
}

test.describe("fit pins beside the content panel @smoke", () => {
  for (const view of ["blog", "gallery"] as const) {
    test(`fits all pins in the map area left of the ${view} panel`, async ({
      page,
      consoleErrors,
      perfReset,
      perfSnapshot,
      recordFlowMetric,
    }, testInfo) => {
      test.skip(
        testInfo.project.name !== "desktop-chromium",
        "desktop side panels only",
      );

      const panelItem = `[data-${view}-pin-id]`;
      const map = new MapPage(page);
      await map.gotoViewTargetPinView(view);
      await page.locator(panelItem).first().waitFor({
        state: "visible",
        timeout: 15_000,
      });
      await map.resetPerfAfterSettle(perfReset);

      await page.getByRole("button", { name: "Fit pins" }).click();
      // Regression: the button dropped the panel inset, so the pins were
      // fitted to the full map and most of them ended up under the panel.
      await expect
        .poll(
          async () => {
            const spread = await pinSpread(page, panelItem);
            if (!spread) return false;
            const stripWidth = spread.panelLeft - spread.mapLeft;
            return (
              spread.minX > spread.mapLeft &&
              spread.maxX < spread.panelLeft &&
              // The camera starts zoomed in on one pin; wait for the full fit.
              spread.maxX - spread.minX > stripWidth / 4
            );
          },
          { timeout: 15_000 },
        )
        .toBe(true);

      const snapshot = await perfSnapshot();
      await finishFlow("map-fit-panel", {
        consoleErrors,
        snapshot,
        recordFlowMetric,
      });
    });
  }
});
