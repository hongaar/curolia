import type { Photo } from "@/types/database";
import { describe, expect, it, vi } from "vitest";
import { pinCoverPhoto, withPinCover } from "./pin-cover";

vi.mock("@/lib/supabase", () => ({ supabase: {} }));

function photo(id: string, sort_order: number, is_cover = false): Photo {
  return { id, sort_order, is_cover } as Photo;
}

describe("pinCoverPhoto", () => {
  it("is null without photos", () => {
    expect(pinCoverPhoto([])).toBeNull();
  });

  it("falls back to the first photo by order", () => {
    expect(pinCoverPhoto([photo("b", 1), photo("a", 0)])?.id).toBe("a");
  });

  it("prefers the chosen photo wherever it is", () => {
    expect(pinCoverPhoto([photo("a", 0), photo("b", 1, true)])?.id).toBe("b");
  });
});

describe("withPinCover", () => {
  it("moves the choice, and null clears it", () => {
    const photos = [photo("a", 0, true), photo("b", 1)];
    const moved = withPinCover(photos, "b");
    expect(moved.map((p) => p.is_cover)).toEqual([false, true]);
    expect(pinCoverPhoto(withPinCover(moved, null))?.id).toBe("a");
  });
});
