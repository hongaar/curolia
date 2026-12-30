import { describe, expect, it } from "vitest";

import { createTerrain, simplify, toPathData, type Point } from "./terrain";

const hill = { x: 400, y: 300, height: 12, radiusX: 120, radiusY: 90 };

describe("createTerrain", () => {
  it("is deterministic for a seed", () => {
    const options = { width: 800, height: 600, hills: [hill], seed: 3 };
    expect(createTerrain(options).paths()).toEqual(
      createTerrain(options).paths(),
    );
    expect(createTerrain({ ...options, seed: 4 }).paths()).not.toEqual(
      createTerrain(options).paths(),
    );
  });

  it("rises to the hill's peak", () => {
    const terrain = createTerrain({
      width: 800,
      height: 600,
      hills: [hill],
      noise: 0,
      base: 2,
    });
    expect(terrain.heightAt(400, 300)).toBeCloseTo(14, 1);
    expect(terrain.heightAt(20, 20)).toBeCloseTo(2, 1);
  });

  it("draws an ellipse around a single hill", () => {
    const terrain = createTerrain({
      width: 800,
      height: 600,
      hills: [hill],
      noise: 0,
      base: 2,
    });
    const lines = terrain.contour(8);
    expect(lines).toHaveLength(1);
    expect(lines[0].closed).toBe(true);
    // 2 + 12 * exp(-d² / 2) = 8 where d = sqrt(2 ln 2) ≈ 1.177 radii.
    const xs = lines[0].points.map(([x]) => x);
    const ys = lines[0].points.map(([, y]) => y);
    expect(Math.max(...xs) - 400).toBeCloseTo(1.177 * 120, 0);
    expect(Math.max(...ys) - 300).toBeCloseTo(1.177 * 90, 0);
  });

  it("finds the closed line around a point", () => {
    const terrain = createTerrain({
      width: 800,
      height: 600,
      hills: [hill],
      noise: 0,
      base: 2,
    });
    const ring = terrain.enclosingLine(400, 300, 8);
    expect(ring).not.toBeNull();
    expect(ring![0]).toEqual(ring![ring!.length - 1]);
    expect(terrain.enclosingLine(20, 20, 8)).toBeNull();
  });

  it("sorts lines into ordinary, index, coast and depth", () => {
    const terrain = createTerrain({
      width: 800,
      height: 600,
      hills: [hill, { x: 150, y: 480, height: -6, radiusX: 50, radiusY: 50 }],
      noise: 0,
      base: 2,
    });
    const paths = terrain.paths();
    expect(paths.lines).toMatch(/^M/);
    expect(paths.indexLines).toMatch(/^M/);
    expect(paths.coast).toMatch(/Z$/);
    expect(paths.depthLines).toMatch(/^M/);
  });

  it("repeats seamlessly as a tile", () => {
    const terrain = createTerrain({
      width: 800,
      height: 600,
      hills: [{ ...hill, x: 780, y: 20 }],
      seed: 5,
      tile: true,
    });
    for (const [x, y] of [
      [0, 130],
      [0, 480],
      [350, 0],
      [610, 0],
    ]) {
      expect(terrain.heightAt(x, y)).toBeCloseTo(
        terrain.heightAt(x === 0 ? 800 : x, y === 0 ? 600 : y),
        6,
      );
    }
  });

  it("joins every crossing into a line without loose ends inside the canvas", () => {
    const terrain = createTerrain({
      width: 800,
      height: 600,
      hills: [hill],
      seed: 11,
    });
    for (let level = terrain.minLevel; level <= terrain.maxLevel; level++) {
      for (const line of terrain.contour(level)) {
        if (line.closed) continue;
        for (const [x, y] of [
          line.points[0],
          line.points[line.points.length - 1],
        ]) {
          expect(x < 0 || x > 800 || y < 0 || y > 600).toBe(true);
        }
      }
    }
  });
});

describe("simplify", () => {
  it("drops points on a straight line", () => {
    const points: Point[] = [
      [0, 0],
      [5, 0.01],
      [10, 0],
      [10, 10],
    ];
    expect(simplify(points, 0.5)).toEqual([
      [0, 0],
      [10, 0],
      [10, 10],
    ]);
  });

  it("keeps the shape of a closed ring", () => {
    const ring: Point[] = [
      [0, 0],
      [10, 0],
      [10, 10],
      [0, 10],
      [0, 0],
    ];
    expect(simplify(ring, 0.5)).toEqual(ring);
  });
});

describe("toPathData", () => {
  it("writes relative segments", () => {
    expect(
      toPathData(
        [
          [1, 2],
          [3.04, 2],
          [3, 5.5],
        ],
        true,
      ),
    ).toBe("M1 2l2 0 0 3.5Z");
  });
});
