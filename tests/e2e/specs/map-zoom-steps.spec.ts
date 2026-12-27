import { mapViewUrlWithCameraAt, seed } from "../fixtures/seed.ts";
import { expect, test } from "../fixtures/test.ts";
import { MapPage } from "../pages/map-page.ts";

for (const view of ["map", "gallery"] as const) {
  test(`${view} view keeps every step of quick zooming`, async ({
    page,
  }, testInfo) => {
    test.skip(
      testInfo.project.name !== "desktop-chromium",
      "desktop zoom buttons",
    );

    const map = new MapPage(page);
    await page.goto(
      mapViewUrlWithCameraAt(view, seed, { ...seed.mapCenter, zoom: 16 }),
    );
    await map.waitForMapReady();
    await map.waitForMapStable();

    const zooms: number[] = [];
    page.on("framenavigated", (frame) => {
      const zoom = new URL(frame.url()).searchParams.get("zoom");
      if (zoom) zooms.push(Number(zoom));
    });

    // Just slower than one zoom animation plus the delay before the camera is
    // written to the URL, so each write lands while the next step is running.
    const zoomOut = page.getByRole("button", { name: "Zoom out" });
    for (let step = 0; step < 3; step += 1) {
      await zoomOut.click();
      await page.waitForTimeout(400);
    }
    await map.waitForMapStable();
    // An undone step would fly the map back shortly after.
    await page.waitForTimeout(2_000);

    expect(zooms.at(-1)).toBeLessThan(15);
    // Zooming out only: going back up means the map undid a step.
    expect(zooms).toEqual([...zooms].sort((a, b) => b - a));
  });
}
