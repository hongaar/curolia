import type { PinWithTags } from "@/lib/pin-with-tags";
import { describe, expect, it } from "vitest";

import { orderedBlogPinList } from "./blog-pin-list-order";

function pin(id: string, fields: Partial<PinWithTags> = {}): PinWithTags {
  return {
    id,
    title: id,
    date: null,
    created_at: "2026-01-01T00:00:00Z",
    ...fields,
  } as PinWithTags;
}

/** Order in which the shared pins query returns them: newest first, undated last. */
const pins = [
  pin("c", { date: "2026-03-01", title: "alpha" }),
  pin("b2", { date: "2026-02-01", title: "Charlie" }),
  pin("b1", { date: "2026-02-01", title: "bravo" }),
  pin("a", { date: "2026-01-01", title: "delta" }),
  pin("undated", { title: null }),
];

function orderedIds(
  order: "chronological" | "alphabetical" | "created",
  direction: "asc" | "desc",
) {
  return orderedBlogPinList(pins, { order, direction }).map(({ id }) => id);
}

describe("orderedBlogPinList", () => {
  it("lists oldest first with undated pins last", () => {
    expect(orderedIds("chronological", "asc")).toEqual([
      "a",
      "b1",
      "b2",
      "c",
      "undated",
    ]);
  });

  it("lists newest first with undated pins last", () => {
    expect(orderedIds("chronological", "desc")).toEqual([
      "c",
      "b1",
      "b2",
      "a",
      "undated",
    ]);
  });

  it("sorts by title regardless of case", () => {
    expect(orderedIds("alphabetical", "asc")).toEqual([
      "c",
      "b1",
      "b2",
      "a",
      "undated",
    ]);
  });

  it("does not reorder the shared query result", () => {
    const before = pins.map(({ id }) => id);
    orderedIds("chronological", "asc");
    expect(pins.map(({ id }) => id)).toEqual(before);
  });
});
