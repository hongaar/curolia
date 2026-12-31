import type { PinWithTags } from "@/lib/pin-with-tags";
import { describe, expect, it } from "vitest";

import { pinTimelineItems, timelineGapRem } from "./pin-timeline";

function pin(id: string, date: string | null, end_date: string | null = null) {
  return {
    id,
    title: id,
    date,
    end_date,
    pin_tags: [],
  } as unknown as PinWithTags;
}

const items = (...pins: PinWithTags[]) => pinTimelineItems(pins, {}, "en-GB");

describe("timelineGapRem", () => {
  it("grows with time but stays bounded", () => {
    expect(timelineGapRem(0)).toBe(0);
    expect(timelineGapRem(-3)).toBe(0);
    expect(timelineGapRem(7)).toBeGreaterThan(timelineGapRem(1));
    expect(timelineGapRem(5000)).toBe(timelineGapRem(50_000));
  });
});

describe("pinTimelineItems", () => {
  it("puts the oldest pin first and undated pins last, off the line", () => {
    const result = items(
      pin("new", "2025-02-01"),
      pin("someday", null),
      pin("old", "2024-06-12"),
    );
    expect(result.map((item) => item.id)).toEqual(["old", "new", "someday"]);
    expect(result.map((item) => Boolean(item.offLine))).toEqual([
      false,
      false,
      true,
    ]);
    expect(result[2]!.periodLabel).toBe("No date");
  });

  it("names each month once, with the year when it changes", () => {
    const result = items(
      pin("a", "2024-06-12"),
      pin("b", "2024-06-30"),
      pin("c", "2024-07-01"),
      pin("d", "2025-07-01"),
    );
    expect(result.map((item) => item.periodLabel)).toEqual([
      "June 2024",
      undefined,
      "July",
      "July 2025",
    ]);
    expect(result.map((item) => item.gapShortened)).toEqual([
      false,
      false,
      false,
      true,
    ]);
  });

  it("measures the gap from the end of the longest stay so far", () => {
    const result = items(
      pin("stay", "2024-06-01", "2024-06-10"),
      pin("during", "2024-06-04"),
      pin("after", "2024-06-11"),
    );
    expect(result.map((item) => item.gapRem)).toEqual([0, 0, 1]);
  });
});
