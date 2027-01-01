import { act, fireEvent, render, screen } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { setImageResizer } from "../../lib/image-sizes";
import { SizedImage } from "./sized-image";

const SRC = "https://img.test/a.jpg";
let scrollIntoView: () => void;

beforeEach(() => {
  vi.stubGlobal(
    "IntersectionObserver",
    class {
      constructor(callback: (entries: { isIntersecting: boolean }[]) => void) {
        scrollIntoView = () => callback([{ isIntersecting: true }]);
      }
      observe() {}
      disconnect() {}
    },
  );
});
afterEach(() => {
  setImageResizer(null);
  vi.unstubAllGlobals();
});

const src = () => screen.getByAltText("photo").getAttribute("src");

describe("SizedImage", () => {
  it("shows the image as uploaded without a resizer", () => {
    render(<SizedImage src={SRC} size="small" alt="photo" />);
    expect(src()).toBe(SRC);
  });

  it("shows a resized address that is known at once", () => {
    setImageResizer((url, size) => `${url}?${size}`);
    render(<SizedImage src={SRC} size="medium" alt="photo" />);
    expect(src()).toBe(`${SRC}?medium`);
  });

  it("asks for an address only when the image comes into view", async () => {
    const ask = vi.fn(async () => `${SRC}?signed`);
    setImageResizer(() => ask);
    render(<SizedImage src={SRC} size="small" alt="photo" />);
    expect(src()).toBeNull();
    expect(ask).not.toHaveBeenCalled();

    await act(async () => scrollIntoView());
    expect(ask).toHaveBeenCalledTimes(1);
    expect(src()).toBe(`${SRC}?signed`);
  });

  it("falls back to the original, and reports only when that fails too", () => {
    setImageResizer((url) => `${url}?broken`);
    const onError = vi.fn();
    render(<SizedImage src={SRC} size="small" alt="photo" onError={onError} />);
    fireEvent.error(screen.getByAltText("photo"));
    expect(src()).toBe(SRC);
    expect(onError).not.toHaveBeenCalled();

    fireEvent.error(screen.getByAltText("photo"));
    expect(onError).toHaveBeenCalledTimes(1);
  });
});
