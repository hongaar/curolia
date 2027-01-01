import { describe, expect, it } from "vitest";
import { TRIP_TIMELINE_MAX_STOPS, tripTimelineWindow } from "./trip-timeline";

describe("tripTimelineWindow", () => {
  it("shows every stop of a short trip", () => {
    expect(tripTimelineWindow(5, 2)).toEqual({ start: 0, end: 5 });
    expect(tripTimelineWindow(TRIP_TIMELINE_MAX_STOPS, 0)).toEqual({
      start: 0,
      end: TRIP_TIMELINE_MAX_STOPS,
    });
  });

  it("centers a long trip on the current stop", () => {
    expect(tripTimelineWindow(100, 50, 25)).toEqual({ start: 38, end: 63 });
  });

  it("stays within the trip at both ends", () => {
    expect(tripTimelineWindow(100, 0, 25)).toEqual({ start: 0, end: 25 });
    expect(tripTimelineWindow(100, 99, 25)).toEqual({ start: 75, end: 100 });
  });

  it("starts at the beginning when the current stop is unknown", () => {
    expect(tripTimelineWindow(100, -1, 25)).toEqual({ start: 0, end: 25 });
  });
});
