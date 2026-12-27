import type { Page } from "@playwright/test";

/** Longer than the wheel-zoom delay, the 280 ms camera sync and a paint. */
const QUIET_MS = 1_000;

/**
 * Wait until the map stops moving and the perf counters stop changing, so
 * counts do not depend on how fast the runner is.
 */
export async function waitForQuiet(page: Page, timeout = 30_000) {
  await page.evaluate(
    async ({ quietMs, timeoutMs }) => {
      const state = () =>
        JSON.stringify([
          window.__curoliaMapIdle ?? 0,
          window.__curoliaPerf?.snapshot().counters ?? {},
        ]);
      const deadline = performance.now() + timeoutMs;
      let last = state();
      let quietSince = performance.now();
      while (performance.now() - quietSince < quietMs) {
        if (performance.now() > deadline) {
          throw new Error(`Map did not go quiet: ${last}`);
        }
        // The helper resolves at once when the camera is still. Never await it
        // alone: an animated route keeps the map from ever reaching idle.
        let moving = Boolean(window.__curoliaMapWhenSettled);
        void window.__curoliaMapWhenSettled?.().then(() => {
          moving = false;
        });
        await new Promise((resolve) => setTimeout(resolve, 50));
        const next = state();
        if (moving || next !== last) {
          last = next;
          quietSince = performance.now();
        }
      }
    },
    { quietMs: QUIET_MS, timeoutMs: timeout },
  );
}
