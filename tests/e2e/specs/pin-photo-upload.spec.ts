import type { Page, Route } from "@playwright/test";

import { authAvailable, authFile } from "../fixtures/auth.ts";
import { expect, test } from "../fixtures/test.ts";
import { MapPage } from "../pages/map-page.ts";

async function pictures(page: Page, names: string[]) {
  const dataUrls = await page.evaluate(
    (count) =>
      Array.from({ length: count }, (_, index) => {
        const canvas = document.createElement("canvas");
        canvas.width = 320;
        canvas.height = 240;
        const ctx = canvas.getContext("2d")!;
        ctx.fillStyle = `hsl(${index * 110 + 20} 70% 50%)`;
        ctx.fillRect(0, 0, 320, 240);
        return canvas.toDataURL("image/png");
      }),
    names.length,
  );
  return names.map((name, index) => ({
    name,
    mimeType: "image/png",
    buffer: Buffer.from(dataUrls[index]!.split(",")[1]!, "base64"),
  }));
}

test.describe("pin photo upload", () => {
  test.use({ storageState: authFile });
  test.skip(!authAvailable(), "E2E auth storage state unavailable");

  test("shows picked photos right away while they upload", async ({ page }) => {
    // Uploads wait here, so the test decides when each one finishes.
    const held: Route[] = [];
    await page.route("**/storage/v1/object/pin-photos/**", async (route) => {
      if (route.request().method() === "POST") held.push(route);
      else await route.continue();
    });

    const map = new MapPage(page);
    await map.gotoTargetPinView();
    await map.clickPinByTitle("E2E Target Pin");
    // A dialog on desktop, a page of its own on a phone.
    await page
      .getByRole("button", { name: "Edit", exact: true })
      .or(page.getByRole("link", { name: "Edit", exact: true }))
      .click();
    const input = page.getByLabel("Upload photos");
    const uploading = page.getByRole("status", { name: "Uploading photo" });
    const photoMenus = page.getByRole("button", { name: "Photo options" });
    await expect(input).toBeAttached();
    await expect(photoMenus).toHaveCount(0);

    await input.setInputFiles(
      await pictures(page, ["a.png", "b.png", "c.png"]),
    );
    await expect(uploading).toHaveCount(3);

    // The first photo joins the grid while the others are still uploading.
    await expect.poll(() => held.length).toBe(1);
    await held[0]!.continue();
    await expect(photoMenus).toHaveCount(1);
    await expect(uploading).toHaveCount(2);

    // A failed upload is reported and does not stop the next one.
    await expect.poll(() => held.length).toBe(2);
    await held[1]!.fulfill({ status: 500, json: { message: "nope" } });
    await expect(page.getByText("Could not upload a photo")).toHaveCount(0);
    await expect.poll(() => held.length).toBe(3);
    await held[2]!.continue();
    await expect(uploading).toHaveCount(0);
    await expect(photoMenus).toHaveCount(2);
    await expect(page.getByText("Could not upload a photo")).toBeVisible();

    for (const left of [1, 0]) {
      await photoMenus.first().click();
      await page.getByRole("menuitem", { name: "Remove photo" }).click();
      await expect(photoMenus).toHaveCount(left);
    }
  });
});
