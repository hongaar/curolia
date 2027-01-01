import { afterEach, describe, expect, it, vi } from "vitest";

import { fitImage, fitWithin } from "./fit-image";

const big = new Uint8Array(2 * 1024 * 1024 + 1);

afterEach(() => vi.unstubAllGlobals());

describe("fitWithin", () => {
  it("shrinks the longer side and keeps the shape", () => {
    expect(fitWithin(4000, 3000, 1024)).toEqual({ width: 1024, height: 768 });
    expect(fitWithin(3000, 4000, 1024)).toEqual({ width: 768, height: 1024 });
  });

  it("does not enlarge a small picture", () => {
    expect(fitWithin(300, 200, 1024)).toEqual({ width: 300, height: 200 });
  });
});

describe("fitImage", () => {
  it("keeps a small picture as it is", async () => {
    const image = new Blob(["x"], { type: "image/png" });
    expect(await fitImage(image, 1024)).toEqual({ blob: image, ext: "png" });
  });

  it("explains which pictures work when one cannot be read", async () => {
    vi.stubGlobal("createImageBitmap", () => Promise.reject(new Error("no")));
    await expect(
      fitImage(new Blob(["x"], { type: "image/heic" }), 1024),
    ).rejects.toThrow("Please choose a JPEG, PNG, GIF, or WebP image.");
    await expect(
      fitImage(new Blob([big], { type: "image/jpeg" }), 1024),
    ).rejects.toThrow("Could not read this image.");
  });
});
