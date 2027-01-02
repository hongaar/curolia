import { authAvailable, authFile } from "../fixtures/auth.ts";
import { seed } from "../fixtures/seed.ts";
import { expect, test } from "../fixtures/test.ts";
import { MapPage } from "../pages/map-page.ts";

const settingsPath = `/${seed.profileSlug}/${seed.secondaryMapSlug}/settings`;

test.describe("unsaved edits", () => {
  test.beforeEach(() => {
    if (!authAvailable()) test.skip();
  });
  test.use({ storageState: authFile });

  test("closing the pin form asks before it drops changes", async ({
    page,
    isMobile,
  }) => {
    const map = new MapPage(page);
    await map.gotoTargetPinView();
    await map.clickPinByTitle("E2E Target Pin");
    const edit = page
      .getByRole("button", { name: "Edit", exact: true })
      .or(page.getByRole("link", { name: "Edit", exact: true }));
    const title = page.getByLabel("Title", { exact: true });
    const dialog = page.getByRole("alertdialog", {
      name: "Discard your changes?",
    });
    // A dialog on desktop, a page of its own on a phone.
    const close = () =>
      isMobile
        ? page.evaluate(() => window.history.back())
        : page.keyboard.press("Escape");

    // Nothing changed, so nothing to ask.
    await edit.click();
    await expect(title).toHaveValue("E2E Target Pin");
    await close();
    await expect(title).toBeHidden();
    await expect(dialog).toBeHidden();

    await edit.click();
    await title.fill("Not saved");
    await close();
    await expect(dialog).toBeVisible();
    await dialog.getByRole("button", { name: "Keep editing" }).click();
    await expect(dialog).toBeHidden();
    await expect(title).toHaveValue("Not saved");

    await close();
    await dialog.getByRole("button", { name: "Discard" }).click();
    await expect(dialog).toBeHidden();
    await expect(title).toBeHidden();
    await expect(edit).toBeVisible();
  });

  test("the browser asks before the tab closes", async ({ page }) => {
    await page.goto(settingsPath);
    const name = page.getByLabel("Map name");
    await expect(name).toHaveValue(seed.secondaryMapName);
    await name.fill("Not saved");

    const asked = page.waitForEvent("dialog");
    void page.close({ runBeforeUnload: true });
    const dialog = await asked;
    expect(dialog.type()).toBe("beforeunload");
    await dialog.dismiss();
    await expect(name).toHaveValue("Not saved");
  });
});
