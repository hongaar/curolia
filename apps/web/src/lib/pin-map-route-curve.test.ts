import { describe, expect, it } from "vitest";

import { curveThroughStops, type LngLatPair } from "./pin-map-route-curve";

describe("curveThroughStops", () => {
  it("passes exactly through every stop, in order", () => {
    const stops: LngLatPair[] = [
      [172.5, -43.45],
      [171, -42.75],
      [170.15, -43.6],
      [172.5, -43.45],
    ];
    const line = curveThroughStops(stops);
    let from = 0;
    for (const stop of stops) {
      from = line.indexOf(stop, from);
      expect(from).toBeGreaterThanOrEqual(0);
    }
  });

  it("turns gently at a stop instead of making a corner", () => {
    const line = curveThroughStops([
      [0, 0],
      [10, 10],
      [20, 0],
    ]);
    const corner = line.findIndex(([lng]) => lng === 10);
    const [a, b, c] = line.slice(corner - 1, corner + 2) as [
      LngLatPair,
      LngLatPair,
      LngLatPair,
    ];
    const turn =
      Math.atan2(b[1] - a[1], b[0] - a[0]) -
      Math.atan2(c[1] - b[1], c[0] - b[0]);
    expect(Math.abs(turn)).toBeLessThan(0.3);
  });

  it("goes around a stop in a round loop where the trip turns back", () => {
    const line = curveThroughStops([
      [0, 1],
      [20, 0],
      [0, -1],
    ]);
    const lats = line.map(([, lat]) => lat);
    expect(Math.max(...lats)).toBeGreaterThan(2);
    expect(Math.min(...lats)).toBeLessThan(-2);
  });

  it("returns along the other side when a trip goes back the same way", () => {
    const line = curveThroughStops([
      [0, 0],
      [20, 0],
      [0, 0],
    ]);
    const lats = line.map(([, lat]) => lat);
    expect(Math.max(...lats)).toBeGreaterThan(1);
    expect(Math.min(...lats)).toBeCloseTo(-Math.max(...lats), 5);
  });

  it("shows no corners on a long leg, however far it is zoomed in", () => {
    const line = curveThroughStops([
      [0, 0],
      [0.1, -0.3],
      [0.3, -0.3],
      [-6, 16],
    ]);
    const turns = line.slice(2).map((c, i) => {
      const [a, b] = [line[i]!, line[i + 1]!];
      const turn =
        Math.atan2(c[1] - b[1], c[0] - b[0]) -
        Math.atan2(b[1] - a[1], b[0] - a[0]);
      return Math.abs(Math.atan2(Math.sin(turn), Math.cos(turn)));
    });
    expect((Math.max(...turns) * 180) / Math.PI).toBeLessThan(8);
    expect(line.length).toBeLessThan(200);
  });

  it("bends the line between only two stops", () => {
    const line = curveThroughStops([
      [0, 0],
      [10, 0],
    ]);
    const middle = line[Math.floor(line.length / 2)]!;
    expect(middle[1]).toBeCloseTo(1.2, 1);
  });

  it("stays close to a short leg beside a long one", () => {
    const line = curveThroughStops([
      [0, 0],
      [40, 0],
      [40, 0.5],
      [0, 1],
    ]);
    expect(Math.max(...line.map(([lng]) => lng))).toBeLessThan(42);
  });

  it("skips stops at the same place and needs two places", () => {
    const line = curveThroughStops([
      [1, 1],
      [1, 1],
      [2, 2],
    ]);
    expect(line.flat().every(Number.isFinite)).toBe(true);
    expect(
      curveThroughStops([
        [1, 1],
        [1, 1],
      ]),
    ).toEqual([]);
    expect(curveThroughStops([])).toEqual([]);
  });
});
