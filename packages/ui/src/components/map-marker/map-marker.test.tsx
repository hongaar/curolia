import { render } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

import { setImageResizer } from "../../lib/image-sizes";
import { createMapMarkerMount, MapMarker } from "./map-marker";

describe("MapMarker", () => {
  it("renders without crashing", () => {
    render(<MapMarker />);
    expect(document.body).toBeTruthy();
  });
});

describe("photo markers", () => {
  const PHOTO = "https://img.test/a.jpg";
  const background = (mount: ReturnType<typeof createMapMarkerMount>) =>
    (mount.element.firstElementChild as HTMLElement).style.backgroundImage;

  /** Images that load, or fail, as soon as they get an address. */
  function stubImages(event: "onload" | "onerror") {
    vi.stubGlobal(
      "Image",
      class {
        onload?: () => void;
        onerror?: () => void;
        set src(_url: string) {
          this[event]?.();
        }
      },
    );
  }

  afterEach(() => {
    setImageResizer(null);
    vi.unstubAllGlobals();
  });

  it("shows the photo at once without a resizer", () => {
    const mount = createMapMarkerMount({ fill: null, photoUrl: PHOTO });
    expect(background(mount)).toContain(PHOTO);
  });

  it("shows the small copy once it has loaded, and keeps it", async () => {
    stubImages("onload");
    const ask = vi.fn(async () => `${PHOTO}?small`);
    setImageResizer(() => ask);
    const mount = createMapMarkerMount({ fill: null, photoUrl: PHOTO });
    expect(background(mount)).toBe("");

    await vi.waitFor(() =>
      expect(background(mount)).toContain(`${PHOTO}?small`),
    );
    mount.update({ hovered: true });
    expect(background(mount)).toContain(`${PHOTO}?small`);
    expect(ask).toHaveBeenCalledTimes(1);
  });

  it("shows the original when the small copy fails", async () => {
    stubImages("onerror");
    setImageResizer((url) => `${url}?small`);
    const mount = createMapMarkerMount({ fill: null, photoUrl: PHOTO });
    await vi.waitFor(() => expect(background(mount)).toContain(`${PHOTO}"`));
  });
});
