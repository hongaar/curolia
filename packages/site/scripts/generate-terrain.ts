/**
 * Writes the contour map artwork of the public site:
 *
 * - `src/assets/terrain/map-light.svg` and `map-dark.svg`: a seamless tile
 *   used as the repeating page background.
 * - `src/content/terrain-shapes.gen.ts`: contour outlines that photos are
 *   clipped to, in 0..1 coordinates.
 *
 * Run `npm run generate:terrain -w @curolia/site` after changing anything
 * here or in `src/lib/terrain.ts`, and commit the result. A test fails when
 * the committed files are out of date.
 */
import { writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

import {
  createTerrain,
  simplify,
  toPathData,
  type Hill,
  type Point,
} from "../src/lib/terrain.ts";

const TILE_WIDTH = 1440;
const TILE_HEIGHT = 1680;

const tileHills: Hill[] = [
  { x: 300, y: 260, height: 9, radiusX: 250, radiusY: 190, rotation: 0.3 },
  { x: 1100, y: 620, height: 11, radiusX: 230, radiusY: 210, rotation: -0.2 },
  { x: 420, y: 1090, height: 8, radiusX: 280, radiusY: 200, rotation: 0.1 },
  { x: 1180, y: 1420, height: 7, radiusX: 220, radiusY: 180, rotation: -0.4 },
  // Hollows that dip below the water line and become lakes.
  { x: 760, y: 330, height: -9, radiusX: 95, radiusY: 60, rotation: -0.35 },
  { x: 760, y: 1330, height: -12, radiusX: 120, radiusY: 70, rotation: 0.4 },
  { x: 150, y: 760, height: -11.5, radiusX: 70, radiusY: 95, rotation: 0.2 },
];

/** Metres between two contour lines, for the height labels. */
const METRES_PER_LEVEL = 40;
/** Spacing of the small survey crosses. */
const TICK_SPACING = 360;

const palettes = {
  light: {
    line: "#7C9A6A",
    lineOpacity: 0.4,
    indexOpacity: 0.7,
    paper: "#f6efd9",
    water: "#bcd8dc",
    shore: "#7fa9b3",
  },
  dark: {
    line: "#7FB89A",
    lineOpacity: 0.2,
    indexOpacity: 0.4,
    paper: "#121a30",
    water: "#172742",
    shore: "#3d6379",
  },
  // For pages in the logo's gold and orange.
  warm: {
    line: "#C4872F",
    lineOpacity: 0.4,
    indexOpacity: 0.7,
    paper: "#fbe7c6",
    water: "#f6d49a",
    shore: "#d9a95a",
  },
  coast: {
    line: "#3F7C8C",
    lineOpacity: 0.34,
    indexOpacity: 0.62,
    paper: "#e2eff0",
    water: "#c3e0e6",
    shore: "#7fb3c0",
  },
  coastDark: {
    line: "#7FC4D1",
    lineOpacity: 0.16,
    indexOpacity: 0.32,
    paper: "#0f2a3a",
    water: "#143648",
    shore: "#2f6377",
  },
  archive: {
    line: "#6E6A78",
    lineOpacity: 0.34,
    indexOpacity: 0.62,
    paper: "#e8e4dc",
    water: "#d5d3d6",
    shore: "#9a94a6",
  },
  archiveDark: {
    line: "#B9A9C9",
    lineOpacity: 0.15,
    indexOpacity: 0.3,
    paper: "#251a2b",
    water: "#31233a",
    shore: "#5d4a6c",
  },
  night: {
    line: "#8FD0A8",
    lineOpacity: 0.2,
    indexOpacity: 0.4,
    paper: "#141d3a",
    water: "#1b2850",
    shore: "#3d5a8a",
  },
  nightDark: {
    line: "#8FD0A8",
    lineOpacity: 0.14,
    indexOpacity: 0.28,
    paper: "#0a1024",
    water: "#101a38",
    shore: "#2c4470",
  },
  warmDark: {
    line: "#E0A93B",
    lineOpacity: 0.18,
    indexOpacity: 0.36,
    paper: "#2a1410",
    water: "#3a1d14",
    shore: "#7a4a22",
  },
};

const round = (value: number) => Math.round(value * 10) / 10;

/** A height label on the middle of the longest line of each index level. */
function heightLabels(
  terrain: ReturnType<typeof createTerrain>,
  paper: string,
): string {
  let labels = "";
  for (let level = 5; level <= terrain.maxLevel; level += 5) {
    const lines = terrain
      .contour(level)
      .filter((line) => line.points.length > 40)
      .sort((a, b) => b.points.length - a.points.length)
      .slice(0, 2);
    for (const [index, line] of lines.entries()) {
      const at = Math.floor(line.points.length * (index === 0 ? 0.3 : 0.7));
      const [x, y] = line.points[at];
      const [nextX, nextY] = line.points[at + 4];
      // Keep clear of the edges, where the tile repeats.
      if (x < 40 || y < 40 || x > TILE_WIDTH - 40 || y > TILE_HEIGHT - 40)
        continue;
      let angle = (Math.atan2(nextY - y, nextX - x) * 180) / Math.PI;
      if (angle > 90) angle -= 180;
      if (angle < -90) angle += 180;
      labels +=
        `<text x="${round(x)}" y="${round(y)}" transform="rotate(${round(angle)} ${round(x)} ${round(y)})" stroke="${paper}">` +
        `${level * METRES_PER_LEVEL}</text>`;
    }
  }
  return labels;
}

function surveyTicks(): string {
  let ticks = "";
  for (let y = TICK_SPACING / 2; y < TILE_HEIGHT; y += TICK_SPACING) {
    for (let x = TICK_SPACING / 2; x < TILE_WIDTH; x += TICK_SPACING) {
      ticks += `M${x - 5} ${y}h10M${x} ${y - 5}v10`;
    }
  }
  return ticks;
}

export function renderTile(theme: keyof typeof palettes): string {
  const terrain = createTerrain({
    width: TILE_WIDTH,
    height: TILE_HEIGHT,
    hills: tileHills,
    seed: 11,
    // High ground, so only the hollows reach the water line.
    base: 6,
    noise: 1.5,
    tile: true,
  });
  const paths = terrain.paths();
  const { line, lineOpacity, indexOpacity, paper, water, shore } =
    palettes[theme];
  return (
    `<svg xmlns="http://www.w3.org/2000/svg" width="${TILE_WIDTH}" height="${TILE_HEIGHT}" viewBox="0 0 ${TILE_WIDTH} ${TILE_HEIGHT}" fill="none" stroke="${line}">` +
    `<path stroke-opacity="${lineOpacity}" d="${paths.lines}"/>` +
    `<path stroke-opacity="${indexOpacity}" stroke-width="1.7" d="${paths.indexLines}"/>` +
    `<path stroke-opacity="${lineOpacity}" d="${surveyTicks()}"/>` +
    `<path fill="${water}" stroke="${shore}" stroke-opacity="0.8" d="${paths.coast}"/>` +
    `<path stroke="${shore}" stroke-opacity="0.45" d="${paths.depthLines}"/>` +
    `<g fill="${line}" fill-opacity="${Math.min(1, indexOpacity + 0.25)}" stroke-width="5" paint-order="stroke" stroke-linejoin="round" font-family="ui-sans-serif,system-ui,sans-serif" font-size="11" text-anchor="middle" dominant-baseline="central">${heightLabels(terrain, paper)}</g>` +
    `</svg>\n`
  );
}

type PhotoShape = { path: string; aspectRatio: number };

function photoShape(
  hill: Hill,
  seed: number,
  level: number,
  size = 700,
): PhotoShape {
  const terrain = createTerrain({
    width: size,
    height: size,
    hills: [hill],
    seed,
    base: 4.2,
    noise: 1.5,
    step: 4,
  });
  const ring = terrain.enclosingLine(hill.x, hill.y, level);
  if (!ring)
    throw new Error(`No closed line at level ${level} for seed ${seed}`);
  const xs = ring.map(([x]) => x);
  const ys = ring.map(([, y]) => y);
  const left = Math.min(...xs);
  const top = Math.min(...ys);
  const width = Math.max(...xs) - left;
  const height = Math.max(...ys) - top;
  const points = ring.map(([x, y]): Point => [
    unit((x - left) / width),
    unit((y - top) / height),
  ]);
  return {
    path: `M${points.map(([x, y]) => `${x} ${y}`).join("L")}Z`,
    aspectRatio: unit(width / height),
  };
}

/** The ground around the main photo: the photo is cut along one of its lines. */
const GROUND_SIZE = 1500;
const GROUND_LEVEL = 15;
const groundPeak: Hill = {
  x: 800,
  y: 720,
  height: 22,
  radiusX: 165,
  radiusY: 195,
  rotation: 0.3,
};

function heroGround() {
  return createTerrain({
    width: GROUND_SIZE,
    height: GROUND_SIZE,
    hills: [
      groundPeak,
      // A shoulder and a few lower tops, so the slope is not a plain cone.
      {
        x: 1120,
        y: 1010,
        height: 5,
        radiusX: 210,
        radiusY: 150,
        rotation: 0.5,
      },
      { x: 380, y: 420, height: 4, radiusX: 190, radiusY: 140, rotation: -0.4 },
      { x: 330, y: 1130, height: 4.5, radiusX: 170, radiusY: 150 },
      {
        x: 1210,
        y: 330,
        height: 3.5,
        radiusX: 160,
        radiusY: 130,
        rotation: 0.2,
      },
      // A tarn below the peak.
      {
        x: 520,
        y: 1010,
        height: -7.5,
        radiusX: 75,
        radiusY: 50,
        rotation: -0.3,
      },
    ],
    seed: 11,
    base: 4.2,
    noise: 1.5,
    step: 4,
  });
}

function ringBox(ring: readonly Point[]) {
  const xs = ring.map(([x]) => x);
  const ys = ring.map(([, y]) => y);
  const left = Math.min(...xs);
  const top = Math.min(...ys);
  return {
    left,
    top,
    width: Math.max(...xs) - left,
    height: Math.max(...ys) - top,
  };
}

const unit = (value: number) => Math.round(value * 1000) / 1000;

function heroRing() {
  const ring = heroGround().enclosingLine(
    groundPeak.x,
    groundPeak.y,
    GROUND_LEVEL,
  );
  if (!ring) throw new Error("No closed line around the main photo");
  return ring;
}

/** The slope below the main photo, down to the surrounding country. */
export function renderGround(): string {
  const terrain = heroGround();
  const { line, lineOpacity, indexOpacity, paper, water, shore } =
    palettes.light;
  let lines = "";
  let indexLines = "";
  let coast = "";
  let depthLines = "";
  let labels = "";
  for (let level = terrain.minLevel; level < GROUND_LEVEL; level++) {
    for (const contourLine of terrain.contour(level)) {
      if (contourLine.points.length < 4) continue;
      const data = toPathData(
        simplify(contourLine.points, 0.45),
        contourLine.closed,
      );
      if (level < 0) depthLines += data;
      else if (level === 0) coast += data;
      else if (level % 5 === 0) indexLines += data;
      else lines += data;
    }
  }
  for (const level of [5, 10]) {
    const longest = terrain
      .contour(level)
      .sort((a, b) => b.points.length - a.points.length)[0];
    if (!longest) continue;
    const at = Math.floor(longest.points.length * 0.62);
    const [x, y] = longest.points[at];
    const [nextX, nextY] = longest.points[at + 4];
    let angle = (Math.atan2(nextY - y, nextX - x) * 180) / Math.PI;
    if (angle > 90) angle -= 180;
    if (angle < -90) angle += 180;
    labels += `<text x="${round(x)}" y="${round(y)}" transform="rotate(${round(angle)} ${round(x)} ${round(y)})" stroke="${paper}">${level * METRES_PER_LEVEL}</text>`;
  }
  return (
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${GROUND_SIZE} ${GROUND_SIZE}" fill="none" stroke="${line}">` +
    `<path stroke-opacity="${lineOpacity + 0.1}" d="${lines}"/>` +
    `<path stroke-opacity="${indexOpacity}" stroke-width="1.7" d="${indexLines}"/>` +
    `<path fill="${water}" stroke="${shore}" stroke-opacity="0.8" d="${coast}"/>` +
    `<path stroke="${shore}" stroke-opacity="0.45" d="${depthLines}"/>` +
    `<g fill="${line}" stroke-width="5" paint-order="stroke" stroke-linejoin="round" font-family="ui-sans-serif,system-ui,sans-serif" font-size="11" text-anchor="middle" dominant-baseline="central">${labels}</g>` +
    `</svg>\n`
  );
}

export function renderShapes(): string {
  const ring = heroRing();
  const box = ringBox(ring);
  const hero = {
    path: `M${ring
      .map(
        ([x, y]) =>
          `${unit((x - box.left) / box.width)} ${unit((y - box.top) / box.height)}`,
      )
      .join("L")}Z`,
    aspectRatio: unit(box.width / box.height),
  };
  const campfire = photoShape(
    { x: 500, y: 500, height: 20, radiusX: 240, radiusY: 175, rotation: 0 },
    56,
    14,
    1000,
  );
  const percent = (value: number) => `${Math.round(value * 1000) / 10}%`;
  return (
    "// Generated by scripts/generate-terrain.ts. Do not edit by hand.\n\n" +
    "/** Contour outlines that photos are clipped to, in 0..1 coordinates. */\n" +
    "export const terrainShapes = {\n" +
    `  hero: {\n    path: "${hero.path}",\n    aspectRatio: ${hero.aspectRatio},\n  },\n` +
    `  campfire: {\n    path: "${campfire.path}",\n    aspectRatio: ${campfire.aspectRatio},\n  },\n` +
    "} as const;\n\n" +
    "/** Where the ground artwork sits, measured against the main photo. */\n" +
    "export const heroGroundBox = {\n" +
    `  width: "${percent(GROUND_SIZE / box.width)}",\n` +
    `  left: "${percent(-box.left / box.width)}",\n` +
    `  top: "${percent(-box.top / box.height)}",\n` +
    "} as const;\n"
  );
}

export const outputs = {
  "src/assets/terrain/map-light.svg": () => renderTile("light"),
  "src/assets/terrain/map-dark.svg": () => renderTile("dark"),
  "src/assets/terrain/hero-ground.svg": renderGround,
  "src/assets/terrain/map-warm.svg": () => renderTile("warm"),
  "src/assets/terrain/map-warm-dark.svg": () => renderTile("warmDark"),
  "src/assets/terrain/map-coast.svg": () => renderTile("coast"),
  "src/assets/terrain/map-coast-dark.svg": () => renderTile("coastDark"),
  "src/assets/terrain/map-archive.svg": () => renderTile("archive"),
  "src/assets/terrain/map-archive-dark.svg": () => renderTile("archiveDark"),
  "src/assets/terrain/map-night.svg": () => renderTile("night"),
  "src/assets/terrain/map-night-dark.svg": () => renderTile("nightDark"),
  "src/content/terrain-shapes.gen.ts": renderShapes,
};

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  for (const [file, render] of Object.entries(outputs)) {
    writeFileSync(new URL(`../${file}`, import.meta.url), render());
    console.log(`wrote ${file}`);
  }
}
