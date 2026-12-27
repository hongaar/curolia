import { defineConfig, devices } from "@playwright/test";
import path from "node:path";
import { fileURLToPath } from "node:url";

const e2eDir = path.dirname(fileURLToPath(import.meta.url));
const webDir = path.resolve(e2eDir, "../../apps/web");
const outDir = "node_modules/.bench-dist";
const port = 4173;

/**
 * Page cost benchmark: measures a production build, not the dev server the
 * E2E suite runs on, because only the build shows real download sizes.
 */
export default defineConfig({
  testDir: "./bench",
  workers: 1,
  timeout: 60_000,
  reporter: [["list"], ["./reporters/page-cost-reporter.ts"]],
  use: {
    ...devices["Desktop Chrome"],
    viewport: { width: 1280, height: 800 },
    baseURL: process.env.E2E_BENCH_URL ?? `http://127.0.0.1:${port}`,
    // A service worker would hide requests from the measurement.
    serviceWorkers: "block",
  },
  globalSetup: "./global-setup.ts",
  webServer: process.env.E2E_BENCH_URL
    ? undefined
    : {
        command: `npx vite build --outDir ${outDir} --emptyOutDir && npx vite preview --outDir ${outDir} --host 127.0.0.1 --port ${port} --strictPort --bypass-lock`,
        cwd: webDir,
        url: `http://127.0.0.1:${port}`,
        reuseExistingServer: false,
        timeout: 180_000,
      },
});
