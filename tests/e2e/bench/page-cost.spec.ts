import { expect, test } from "@playwright/test";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

import { seed } from "../fixtures/seed.ts";
import { measurePage, type PageCost } from "./measure-page.ts";

const e2eDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const authFile = path.join(e2eDir, ".auth/user.json");
const limits = JSON.parse(
  fs.readFileSync(path.resolve(e2eDir, "../baselines/page-cost.json"), "utf8"),
) as Record<string, PageCost>;

const enforce = process.env.E2E_ENFORCE_BASELINE !== "0";
const viewUrl = (view: string) => seed.mapUrl.replace(/map$/, view);

const PAGES = [
  { name: "landing", url: "/for/travel", ready: "h1" },
  { name: "login", url: "/login", ready: "#email" },
  { name: "map", url: seed.mapUrl, ready: ".maplibregl-marker" },
  { name: "blog", url: viewUrl("blog"), ready: "[data-blog-pin-id]" },
  { name: "gallery", url: viewUrl("gallery"), ready: "[data-gallery-pin-id]" },
  {
    name: "map, signed in",
    url: seed.mapUrl,
    ready: ".maplibregl-marker",
    signedIn: true,
  },
];

for (const { name, url, ready, signedIn } of PAGES) {
  test.describe(() => {
    if (signedIn) test.use({ storageState: authFile });

    test(name, async ({ page }, testInfo) => {
      const measured = await measurePage(page, url, ready);
      const limit = limits[name]!;
      testInfo.annotations.push({
        type: "page-cost",
        description: JSON.stringify({ ...measured, limit }),
      });

      if (!enforce) return;
      for (const metric of Object.keys(limit) as (keyof PageCost)[]) {
        const detail =
          metric === "duplicateApiRequests"
            ? ` (${measured.duplicates.join(", ")})`
            : "";
        expect
          .soft(
            measured.cost[metric],
            `${name}: ${metric} is over its limit in tests/baselines/page-cost.json${detail}`,
          )
          .toBeLessThanOrEqual(limit[metric]);
      }
    });
  });
}
