import { authAvailable, authFile } from "../fixtures/auth.ts";
import { seed } from "../fixtures/seed.ts";
import { expect, test } from "../fixtures/test.ts";

test.describe("page title", () => {
  test.beforeEach(() => {
    if (!authAvailable()) test.skip();
  });
  test.use({ storageState: authFile });

  test("follows the current screen", async ({ page }) => {
    const mapTitle = "E2E Dense Map — Curolia";
    const pinTitle = `E2E Target Pin — ${mapTitle}`;
    const viewUrl = (view: string) => seed.mapUrl.replace(/map$/, view);
    // Client-side navigation, so screens replace and stack on each other.
    const go = (url: string) =>
      page.evaluate((to) => {
        window.history.pushState(null, "", to);
        window.dispatchEvent(new PopStateEvent("popstate"));
      }, url);

    await page.goto(seed.mapUrl);
    await expect(page).toHaveTitle(mapTitle, { timeout: 60_000 });

    const steps: Array<[url: string, title: string]> = [
      [`${seed.mapUrl}?pin=${seed.targetPinSlug}`, pinTitle],
      [viewUrl(`pin/${seed.targetPinSlug}`), pinTitle],
      [viewUrl(`pin/${seed.targetPinSlug}/edit`), `Edit ${pinTitle}`],
      [seed.mapUrl, mapTitle],
      [viewUrl("settings"), `Map settings — ${mapTitle}`],
      [viewUrl("blog"), `${mapTitle} blog`],
      [viewUrl("gallery"), `${mapTitle} gallery`],
      [`/${seed.profileSlug}`, "E2E Seed — Curolia"],
      ["/settings", "Settings — Curolia"],
      [seed.secondaryMapUrl, `${seed.secondaryMapName} — Curolia`],
      ["/privacy", "Privacy Policy — Curolia"],
    ];
    for (const [url, title] of steps) {
      await go(url);
      await expect(page, url).toHaveTitle(title, { timeout: 15_000 });
    }

    await page.goBack();
    await expect(page).toHaveTitle(`${seed.secondaryMapName} — Curolia`);
  });
});
