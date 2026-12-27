import type { Page, Request } from "@playwright/test";
import { gzipSync } from "node:zlib";

/** Same on every run of the same code and seed, so these can have hard limits. */
export type PageCost = {
  /** Compressed JavaScript the page loads. */
  jsKb: number;
  /** Compressed CSS the page loads. */
  cssKb: number;
  /** Data requests to Supabase. */
  apiRequests: number;
  /** Requests to Supabase that repeat an identical earlier one. */
  duplicateApiRequests: number;
  /** Map markers in the document. */
  markers: number;
};

/** Depend on the machine, so these are reported and never fail a run. */
export type PageTimings = {
  firstPaintMs: number;
  scriptMs: number;
  layoutMs: number;
};

export type PageMeasurement = {
  cost: PageCost;
  timings: PageTimings;
  /** API paths requested more than once, to make a failure easy to trace. */
  duplicates: string[];
};

const QUIET_MS = 1_000;
const EMPTY_MAP_STYLE = { version: 8, sources: {}, layers: [] };

function isLocal(url: URL): boolean {
  return url.hostname === "127.0.0.1" || url.hostname === "localhost";
}

/** Leaves out auth: a stored session refreshes its token depending on its age. */
function isApiRequest(request: Request): boolean {
  return (
    request.method() !== "OPTIONS" &&
    /^\/(rest|storage|functions)\/v1\//.test(new URL(request.url()).pathname)
  );
}

function toKb(bytes: number): number {
  return Math.round(bytes / 1024);
}

/**
 * Open `url` and add up what it costs until the page is ready and the network
 * is quiet. Leaves out downloads the app deliberately saves for idle time.
 */
export async function measurePage(
  page: Page,
  url: string,
  readySelector: string,
): Promise<PageMeasurement> {
  // Map tiles come from outside: leave them out, they vary and need internet.
  await page.route(
    (target) => !isLocal(target),
    (route) =>
      route.request().url().includes("/styles/")
        ? route.fulfill({ json: EMPTY_MAP_STYLE })
        : route.fulfill({ status: 204, body: "" }),
  );
  await page.addInitScript(() => {
    window.requestIdleCallback = () => 0;
  });

  const inFlight = new Set<Request>();
  const finished: Request[] = [];
  let lastActivity = Date.now();
  page.on("request", (request) => {
    inFlight.add(request);
    lastActivity = Date.now();
  });
  const settle = (request: Request) => {
    inFlight.delete(request);
    finished.push(request);
    lastActivity = Date.now();
  };
  page.on("requestfinished", settle);
  page.on("requestfailed", settle);

  const cdp = await page.context().newCDPSession(page);
  await cdp.send("Performance.enable");

  await page.goto(url);
  await page.locator(readySelector).first().waitFor();
  while (inFlight.size > 0 || Date.now() - lastActivity < QUIET_MS) {
    await page.waitForTimeout(100);
  }

  let jsBytes = 0;
  let cssBytes = 0;
  const seen = new Set<string>();
  const duplicates: string[] = [];
  let apiRequests = 0;
  for (const request of finished) {
    const { pathname, hostname, search } = new URL(request.url());
    if (isApiRequest(request)) {
      apiRequests += 1;
      const key = `${request.method()} ${pathname}${search} ${request.postData() ?? ""}`;
      if (seen.has(key)) duplicates.push(`${request.method()} ${pathname}`);
      seen.add(key);
      continue;
    }
    const isJs = pathname.endsWith(".js");
    if (!isJs && !pathname.endsWith(".css")) continue;
    if (!isLocal(new URL(`http://${hostname}`))) continue;
    // Compress here instead of trusting the header, so the size does not
    // depend on how the preview server happens to be set up.
    const response = await request.response();
    if (!response?.ok()) continue;
    const size = gzipSync(await response.body()).byteLength;
    if (isJs) jsBytes += size;
    else cssBytes += size;
  }

  const { metrics } = await cdp.send("Performance.getMetrics");
  const seconds = (name: string) =>
    metrics.find((metric) => metric.name === name)?.value ?? 0;
  const firstPaintMs = await page.evaluate(
    () =>
      performance.getEntriesByName("first-contentful-paint")[0]?.startTime ?? 0,
  );

  return {
    cost: {
      jsKb: toKb(jsBytes),
      cssKb: toKb(cssBytes),
      apiRequests,
      duplicateApiRequests: duplicates.length,
      markers: await page.locator(".maplibregl-marker").count(),
    },
    timings: {
      firstPaintMs: Math.round(firstPaintMs),
      scriptMs: Math.round(seconds("ScriptDuration") * 1000),
      layoutMs: Math.round(
        (seconds("LayoutDuration") + seconds("RecalcStyleDuration")) * 1000,
      ),
    },
    duplicates,
  };
}
