import { describe, expect, it } from "vitest";

import { computeTripTimelineDayGaps } from "./trip-timeline-gaps";

const gaps = (...dates: string[]) =>
  computeTripTimelineDayGaps(dates.map((date) => ({ date })));

describe("computeTripTimelineDayGaps", () => {
  it("counts the days between stops", () => {
    expect(gaps("2025-06-01", "2025-06-05", "2025-07-01")).toEqual([0, 4, 26]);
  });

  it("leaves no gap between stops on the same date", () => {
    expect(gaps("2025-06-01", "2025-06-01", "2025-06-02")).toEqual([0, 0, 1]);
  });

  it("counts whole days when the clocks change", () => {
    expect(gaps("2025-03-29", "2025-03-30", "2025-03-31")).toEqual([0, 1, 1]);
  });

  it("keeps a stop with an unreadable date apart", () => {
    expect(gaps("2025-06-01", "", "2025-06-02")).toEqual([0, 1, 1]);
  });
});
