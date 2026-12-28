import { fireEvent, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

import { PinPhotoLightbox } from "./pin-photo-lightbox";

const photos = ["a", "b", "c"].map((id) => ({
  id,
  url: `https://example.com/${id}.jpg`,
}));

function renderLightbox(items = photos) {
  render(
    <PinPhotoLightbox open onOpenChange={() => undefined} items={items} />,
  );
  return document.querySelector('[data-slot="photo-lightbox"]')!;
}

type Point = [x: number, y: number];

const touch = ([clientX, clientY]: Point) => ({ clientX, clientY });

function swipe(target: Element, from: Point, to: Point) {
  fireEvent.touchStart(target, { touches: [touch(from)] });
  fireEvent.touchMove(target, { touches: [touch(to)] });
  fireEvent.touchEnd(target, { touches: [] });
}

describe("PinPhotoLightbox swipe", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("shows the next photo on a swipe left", () => {
    swipe(renderLightbox(), [600, 300], [200, 310]);
    expect(screen.getByText("2 / 3")).toBeTruthy();
  });

  it("wraps to the last photo on a swipe right from the first", () => {
    swipe(renderLightbox(), [200, 300], [600, 310]);
    expect(screen.getByText("3 / 3")).toBeTruthy();
  });

  it("stays on the photo after a short drag", () => {
    swipe(renderLightbox(), [300, 300], [270, 300]);
    expect(screen.getByText("1 / 3")).toBeTruthy();
  });

  it("ignores vertical drags", () => {
    swipe(renderLightbox(), [600, 100], [400, 600]);
    expect(screen.getByText("1 / 3")).toBeTruthy();
  });

  it("ignores a pinch", () => {
    const lightbox = renderLightbox();
    fireEvent.touchStart(lightbox, { touches: [touch([600, 300])] });
    fireEvent.touchStart(lightbox, {
      touches: [touch([600, 300]), touch([700, 300])],
    });
    fireEvent.touchMove(lightbox, {
      touches: [touch([200, 300]), touch([900, 300])],
    });
    fireEvent.touchEnd(lightbox, { touches: [touch([200, 300])] });
    fireEvent.touchEnd(lightbox, { touches: [] });
    expect(screen.getByText("1 / 3")).toBeTruthy();
  });

  it("leaves dragging to the browser while zoomed in", () => {
    vi.stubGlobal(
      "visualViewport",
      Object.assign(new EventTarget(), { scale: 2 }),
    );
    swipe(renderLightbox(), [600, 300], [200, 300]);
    expect(screen.getByText("1 / 3")).toBeTruthy();
  });

  it("does not move a single photo", () => {
    swipe(renderLightbox(photos.slice(0, 1)), [600, 300], [200, 300]);
    expect(screen.getByText("1 / 1")).toBeTruthy();
    expect(document.querySelectorAll("img")).toHaveLength(1);
  });
});
