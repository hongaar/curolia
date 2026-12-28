import type { Page } from "@playwright/test";

import {
  clusterCamera,
  mapUrlWithCamera,
  mapUrlWithCameraAt,
  mapViewUrlWithCameraAt,
  seed,
  targetPinCamera,
} from "../fixtures/seed.ts";
import { waitForQuiet } from "../lib/wait-for-quiet.ts";

export class MapPage {
  constructor(private readonly page: Page) {}

  async gotoMap(pinSlug?: string): Promise<void> {
    await this.page.goto(mapUrlWithCamera(seed, pinSlug));
    await this.waitForMapReady();
  }

  async gotoTargetPinView(): Promise<void> {
    await this.page.goto(mapUrlWithCameraAt(seed, targetPinCamera()));
    await this.waitForMapReady();
  }

  async gotoViewTargetPinView(view: "blog" | "gallery"): Promise<void> {
    await this.page.goto(mapViewUrlWithCameraAt(view, seed, targetPinCamera()));
    await this.waitForMapReady();
  }

  async gotoClusterView(): Promise<void> {
    await this.page.goto(mapUrlWithCameraAt(seed, clusterCamera()));
    await this.waitForMapReady();
  }

  /** Wait until MapLibre reports the camera is not moving. */
  async waitForMapStable(timeout = 60_000): Promise<void> {
    await this.page.waitForFunction(
      () => typeof window.__curoliaMapWhenSettled === "function",
      { timeout },
    );
    await this.page.evaluate(
      ({ timeoutMs }) => {
        const settle = window.__curoliaMapWhenSettled;
        if (!settle) {
          throw new Error("__curoliaMapWhenSettled is not available");
        }
        return new Promise<void>((resolve, reject) => {
          const timer = setTimeout(
            () => reject(new Error("Map settle timeout")),
            timeoutMs,
          );
          void settle().then(
            () => {
              clearTimeout(timer);
              resolve();
            },
            (error: unknown) => {
              clearTimeout(timer);
              reject(error);
            },
          );
        });
      },
      { timeoutMs: timeout },
    );
  }

  async waitForMapReady(): Promise<void> {
    await this.page
      .getByText("Loading", { exact: false })
      .waitFor({
        state: "detached",
        timeout: 60_000,
      })
      .catch(() => undefined);
    await this.page.locator("[data-curolia-pin-map]").waitFor({
      state: "visible",
      timeout: 60_000,
    });
    await this.page.waitForFunction(() => (window.__curoliaMapIdle ?? 0) >= 1, {
      timeout: 60_000,
    });
    await this.waitForMapStable();
  }

  async getMapStyleKey(): Promise<string> {
    return this.page.evaluate(() => window.__curoliaMapStyleKey ?? "");
  }

  async waitForMapStyleKey(expected: string, timeout = 60_000): Promise<void> {
    await this.page.waitForFunction(
      (key) => window.__curoliaMapStyleKey === key,
      expected,
      { timeout },
    );
    await this.waitForMapStable();
  }

  async switchToMap(
    mapName: string,
    mapSlug: string,
    view: "map" | "blog" | "gallery" = "map",
  ): Promise<void> {
    const idleBefore = await this.page.evaluate(
      () => window.__curoliaMapIdle ?? 0,
    );
    await this.page.getByRole("button", { name: "Select map" }).click();
    await this.page
      .getByRole("menuitem", { name: mapName, exact: true })
      .click();
    await this.page.waitForURL(
      (url) => {
        try {
          return new URL(url).pathname.endsWith(`/${mapSlug}/${view}`);
        } catch {
          return false;
        }
      },
      { timeout: 60_000, waitUntil: "commit" },
    );
    await this.page
      .getByRole("button", { name: "Select map" })
      .filter({ hasText: mapName })
      .waitFor({ state: "visible", timeout: 60_000 });
    await this.page.waitForFunction(
      (prev) => (window.__curoliaMapIdle ?? 0) > prev,
      idleBefore,
      { timeout: 60_000 },
    );
    await this.waitForMapReady();
  }

  async resetPerfAfterSettle(perfReset: () => Promise<void>): Promise<void> {
    await this.waitForMapStable();
    await perfReset();
  }

  pinMarker(pinId: string) {
    return this.page.locator(`[data-pin-id="${pinId}"] button`);
  }

  async clickPinByTitle(title: string): Promise<void> {
    const marker = this.page.getByRole("button", { name: title });
    await marker.waitFor({ state: "visible", timeout: 15_000 });
    await marker.click();
  }

  async clickMapPinMarker(
    pinId: string,
    options?: { force?: boolean },
  ): Promise<void> {
    const marker = this.pinMarker(pinId);
    await marker.waitFor({ state: "attached", timeout: 15_000 });
    if (options?.force) {
      // The marker may sit under a side panel; a forced click at its center
      // would hit the panel. Dispatch on the element (pointerdown arms the
      // marker's click guard).
      await marker.dispatchEvent("pointerdown");
      await marker.dispatchEvent("click");
      return;
    }
    await marker.click();
  }

  async clickPin(pinId: string): Promise<void> {
    if (pinId === seed.targetPinId) {
      await this.gotoTargetPinView();
      await this.clickPinByTitle("E2E Target Pin");
      return;
    }
    if (pinId === seed.clusterPinId) {
      await this.clickClusterMarker();
      return;
    }
    const marker = this.pinMarker(pinId);
    await marker.waitFor({ state: "visible", timeout: 15_000 });
    await marker.click();
  }

  async clickClusterMarker(options?: { navigate?: boolean }): Promise<void> {
    if (options?.navigate !== false) {
      await this.gotoClusterView();
    }

    for (let attempt = 0; attempt < 4; attempt += 1) {
      const clusterBtn = this.page.getByRole("button", {
        name: /overlapping pins/i,
      });
      await clusterBtn.waitFor({ state: "visible", timeout: 10_000 });
      await clusterBtn.click();

      const picker = this.page.getByRole("listbox").first();
      const closeButton = this.page.getByRole("button", {
        name: "Close pin details",
      });
      const bottomSheet = this.bottomSheet();
      const pinUiOpened = await Promise.race([
        picker.waitFor({ state: "visible", timeout: 10_000 }).then(() => true),
        closeButton
          .waitFor({ state: "visible", timeout: 10_000 })
          .then(() => true),
        bottomSheet
          .waitFor({ state: "visible", timeout: 10_000 })
          .then(() => true),
      ]).catch(() => false);
      if (pinUiOpened) {
        return;
      }

      await this.waitForMapStable(10_000);
    }

    throw new Error("Cluster click did not open pin UI after zoom attempts");
  }

  bottomSheet() {
    return this.page.locator('[data-slot="bottom-sheet"]');
  }

  async panMap(deltaX: number, deltaY: number, steps = 8): Promise<void> {
    const map = this.page.locator("[data-curolia-pin-map]");
    const box = await map.boundingBox();
    if (!box) throw new Error("Map container not found");
    const startX = box.x + box.width / 2;
    const startY = box.y + box.height / 2;
    await this.page.mouse.move(startX, startY);
    await this.page.mouse.down();
    await this.page.mouse.move(startX + deltaX, startY + deltaY, { steps });
    await this.page.mouse.up();
    await waitForQuiet(this.page);
  }

  async zoomMap(deltaY: number): Promise<void> {
    const map = this.page.locator("[data-curolia-pin-map]");
    const box = await map.boundingBox();
    if (!box) throw new Error("Map container not found");
    await this.page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
    await this.page.mouse.wheel(0, deltaY);
    await waitForQuiet(this.page);
  }
}

export class SearchPanel {
  constructor(private readonly page: Page) {}

  private searchInput() {
    return this.page.getByRole("combobox", {
      name: "Search maps, pins, actions, and pages",
    });
  }

  async open(): Promise<void> {
    const input = this.searchInput();
    const viewport = this.page.viewportSize();
    const useKeyboard = viewport !== null && viewport.width >= 768;

    if (useKeyboard) {
      await this.page.keyboard.press(
        process.platform === "darwin" ? "Meta+k" : "Control+k",
      );
    } else {
      await input.click();
    }

    await input.waitFor({ state: "visible", timeout: 10_000 });
  }

  async searchAndPickPin(query: string): Promise<void> {
    const input = this.searchInput();
    await input.fill(query);
    await this.page.locator("#curolia-search-listbox").waitFor({
      state: "visible",
    });
    await this.page
      .locator('[id^="curolia-search-listbox-option-pin-"]')
      .first()
      .click();
  }

  async searchAndPickPlace(query: string): Promise<void> {
    await this.searchInput().fill(query);
    await this.page
      .locator('[id^="curolia-search-listbox-option-place-"]')
      .first()
      .click();
  }
}
