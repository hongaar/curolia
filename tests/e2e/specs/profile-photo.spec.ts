import { authAvailable, authFile } from "../fixtures/auth.ts";
import { expect, test } from "../fixtures/test.ts";

test.describe("profile photo", () => {
  test.use({ storageState: authFile });
  test.skip(!authAvailable(), "E2E auth storage state unavailable");

  test("a big camera photo is made smaller, and a new photo shows at once", async ({
    page,
  }, testInfo) => {
    test.skip(
      testInfo.project.name.includes("mobile"),
      "both projects share one profile",
    );
    await page.goto("/profile");
    const remove = page.getByRole("button", { name: "Remove photo" });
    await expect(page.getByLabel("Upload profile photo")).toBeEnabled();

    // Noise does not compress, so this is as heavy as a real photo.
    const dataUrl = await page.evaluate(() => {
      const canvas = document.createElement("canvas");
      canvas.width = 2400;
      canvas.height = 1600;
      const ctx = canvas.getContext("2d")!;
      const pixels = ctx.createImageData(2400, 1600);
      for (let i = 0; i < pixels.data.length; i++) {
        pixels.data[i] = i % 4 === 3 ? 255 : Math.random() * 255;
      }
      ctx.putImageData(pixels, 0, 0);
      return canvas.toDataURL("image/jpeg", 0.95);
    });
    const buffer = Buffer.from(dataUrl.split(",")[1]!, "base64");
    expect(buffer.length).toBeGreaterThan(2 * 1024 * 1024);

    const stored = page.waitForResponse(
      (response) =>
        response.url().includes("/storage/v1/object/avatars/") &&
        response.request().method() === "POST",
    );
    await page.getByLabel("Upload profile photo").setInputFiles({
      name: "camera.jpg",
      mimeType: "image/jpeg",
      buffer,
    });
    const upload = await stored;
    expect(upload.ok()).toBe(true);
    await expect(page.getByText("Photo updated")).toBeVisible();

    const size = await page.evaluate(
      async (url) => {
        const response = await fetch(url, { cache: "no-store" });
        const bitmap = await createImageBitmap(await response.blob());
        return [bitmap.width, bitmap.height];
      },
      upload.url().replace("/object/avatars/", "/object/public/avatars/"),
    );
    expect(size).toEqual([1024, 683]);

    // The widths of the profile photos on screen, to tell which one is shown.
    const shown = () =>
      page
        .locator('img[src*="/avatars/"]')
        .evaluateAll((images) => [
          ...new Set(
            images.map((image) => (image as HTMLImageElement).naturalWidth),
          ),
        ]);
    await expect.poll(shown).toEqual([1024]);

    // Another photo of the same type takes its place, also on screen.
    const small = await page.evaluate(() => {
      const canvas = document.createElement("canvas");
      canvas.width = 200;
      canvas.height = 100;
      return canvas.toDataURL("image/jpeg");
    });
    await page.getByLabel("Upload profile photo").setInputFiles({
      name: "other.jpg",
      mimeType: "image/jpeg",
      buffer: Buffer.from(small.split(",")[1]!, "base64"),
    });
    await expect.poll(shown).toEqual([200]);

    await expect(remove).toBeEnabled();
    await remove.click();
    await expect(remove).toBeDisabled();
  });
});
