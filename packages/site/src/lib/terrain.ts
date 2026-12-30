/**
 * Topographic map generator for the public site's background.
 *
 * A smooth height field (gaussian hills plus long-wave noise) is contoured
 * with marching squares into SVG path data: ordinary lines, index lines
 * (every fifth level), the coast (level 0) and depth lines below it. The
 * output is deterministic for a given seed, so it can be generated at build
 * time and shipped as a static asset.
 */

export type Point = readonly [x: number, y: number];

export type Hill = {
  x: number;
  y: number;
  /** Peak height in contour levels. */
  height: number;
  radiusX: number;
  radiusY: number;
  /** Rotation in radians. */
  rotation?: number;
};

export type TerrainOptions = {
  width: number;
  height: number;
  hills: readonly Hill[];
  seed?: number;
  /** Height of flat ground in contour levels. */
  base?: number;
  /** Amplitude of the long-wave noise in contour levels. */
  noise?: number;
  /** Grid cell size in pixels. Smaller is smoother and slower. */
  step?: number;
  /**
   * Make the map repeat seamlessly in both directions, so it can be used as a
   * repeating background. Width and height must be multiples of `step`.
   */
  tile?: boolean;
};

export type ContourLine = {
  level: number;
  points: Point[];
  closed: boolean;
};

export type TerrainPaths = {
  /** Ordinary contour lines. */
  lines: string;
  /** Every fifth level, drawn heavier. */
  indexLines: string;
  coast: string;
  /** Depth lines below the coast. */
  depthLines: string;
};

export type Terrain = {
  width: number;
  height: number;
  minLevel: number;
  maxLevel: number;
  /** Height at a pixel position, in contour levels. */
  heightAt(x: number, y: number): number;
  /** All lines of one level that touch the canvas. */
  contour(level: number): ContourLine[];
  /** The smallest closed line of `level` around a point, e.g. to clip a photo to the terrain. */
  enclosingLine(x: number, y: number, level: number): Point[] | null;
  paths(): TerrainPaths;
};

const MARGIN_CELLS = 2;

/** Small deterministic random number generator (mulberry32). */
function createRandom(seed: number): () => number {
  let state = seed >>> 0;
  return () => {
    state = (state + 0x6d2b79f5) >>> 0;
    let t = state;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function buildHeightField(
  options: Required<Omit<TerrainOptions, "hills">> &
    Pick<TerrainOptions, "hills">,
) {
  const { width, height, hills, seed, base, noise, step, tile } = options;
  const cols = Math.ceil(width / step) + 1 + MARGIN_CELLS * 2;
  const rows = Math.ceil(height / step) + 1 + MARGIN_CELLS * 2;
  const origin = -MARGIN_CELLS * step;
  const field = new Float64Array(cols * rows).fill(base);

  for (const hill of hills) {
    const cos = Math.cos(hill.rotation ?? 0);
    const sin = Math.sin(hill.rotation ?? 0);
    for (let row = 0; row < rows; row++) {
      let dy = origin + row * step - hill.y;
      if (tile) dy -= Math.round(dy / height) * height;
      for (let col = 0; col < cols; col++) {
        let dx = origin + col * step - hill.x;
        if (tile) dx -= Math.round(dx / width) * width;
        const u = dx * cos + dy * sin;
        const v = -dx * sin + dy * cos;
        field[row * cols + col] +=
          hill.height *
          Math.exp(
            -(
              (u * u) / (2 * hill.radiusX ** 2) +
              (v * v) / (2 * hill.radiusY ** 2)
            ),
          );
      }
    }
  }

  const random = createRandom(seed);
  const waves = 26;
  for (let wave = 0; wave < waves; wave++) {
    const length = 170 * (1300 / 170) ** (wave / (waves - 1));
    const direction = random() * Math.PI * 2;
    const phase = random() * Math.PI * 2;
    const amplitude = noise * (length / 1300) ** 0.9;
    let kx = (Math.cos(direction) * 2 * Math.PI) / length;
    let ky = (Math.sin(direction) * 2 * Math.PI) / length;
    if (tile) {
      // Whole numbers of waves across the tile make the edges meet.
      kx = (Math.round((kx * width) / (2 * Math.PI)) * 2 * Math.PI) / width;
      ky = (Math.round((ky * height) / (2 * Math.PI)) * 2 * Math.PI) / height;
    }
    for (let row = 0; row < rows; row++) {
      const y = origin + row * step;
      for (let col = 0; col < cols; col++) {
        const x = origin + col * step;
        field[row * cols + col] +=
          amplitude * Math.sin(x * kx + y * ky + phase);
      }
    }
  }

  return { field, cols, rows, origin };
}

/** Ramer-Douglas-Peucker simplification. */
export function simplify(points: readonly Point[], tolerance: number): Point[] {
  if (points.length < 3) return [...points];
  const keep = new Uint8Array(points.length);
  keep[0] = 1;
  keep[points.length - 1] = 1;
  const stack: [number, number][] = [[0, points.length - 1]];
  while (stack.length > 0) {
    const [first, last] = stack.pop()!;
    if (last <= first + 1) continue;
    const [ax, ay] = points[first];
    const dx = points[last][0] - ax;
    const dy = points[last][1] - ay;
    const length = Math.hypot(dx, dy);
    let worst = 0;
    let worstIndex = -1;
    for (let i = first + 1; i < last; i++) {
      const px = points[i][0] - ax;
      const py = points[i][1] - ay;
      // A closed ring starts and ends on the same point: measure from that point instead.
      const distance =
        length > 1e-6
          ? Math.abs(px * dy - py * dx) / length
          : Math.hypot(px, py);
      if (distance > worst) {
        worst = distance;
        worstIndex = i;
      }
    }
    if (worst > tolerance) {
      keep[worstIndex] = 1;
      stack.push([first, worstIndex], [worstIndex, last]);
    }
  }
  return points.filter((_, i) => keep[i] === 1);
}

/** Compact SVG path data with relative segments, rounded to one decimal. */
export function toPathData(points: readonly Point[], closed: boolean): string {
  if (points.length === 0) return "";
  const round = (value: number) => Math.round(value * 10) / 10;
  let previousX = round(points[0][0]);
  let previousY = round(points[0][1]);
  let data = `M${previousX} ${previousY}l`;
  const segments: string[] = [];
  for (let i = 1; i < points.length; i++) {
    const x = round(points[i][0]);
    const y = round(points[i][1]);
    segments.push(`${round(x - previousX)} ${round(y - previousY)}`);
    previousX = x;
    previousY = y;
  }
  data += segments.join(" ");
  return closed ? `${data}Z` : data;
}

function containsPoint(ring: readonly Point[], x: number, y: number): boolean {
  let inside = false;
  for (let i = 0, j = ring.length - 1; i < ring.length; j = i++) {
    const [xi, yi] = ring[i];
    const [xj, yj] = ring[j];
    if (yi > y !== yj > y && x < ((xj - xi) * (y - yi)) / (yj - yi) + xi)
      inside = !inside;
  }
  return inside;
}

function ringArea(ring: readonly Point[]): number {
  let sum = 0;
  for (let i = 0, j = ring.length - 1; i < ring.length; j = i++) {
    sum += ring[j][0] * ring[i][1] - ring[i][0] * ring[j][1];
  }
  return Math.abs(sum) / 2;
}

export function createTerrain(options: TerrainOptions): Terrain {
  const { width, height, hills } = options;
  const step = options.step ?? 8;
  const { field, cols, rows, origin } = buildHeightField({
    width,
    height,
    hills,
    seed: options.seed ?? 7,
    base: options.base ?? 2,
    noise: options.noise ?? 1.4,
    step,
    tile: options.tile ?? false,
  });

  let lowest = Infinity;
  let highest = -Infinity;
  for (const value of field) {
    if (value < lowest) lowest = value;
    if (value > highest) highest = value;
  }

  function heightAt(x: number, y: number): number {
    const col = Math.min(Math.max((x - origin) / step, 0), cols - 1.000001);
    const row = Math.min(Math.max((y - origin) / step, 0), rows - 1.000001);
    const c0 = Math.floor(col);
    const r0 = Math.floor(row);
    const fc = col - c0;
    const fr = row - r0;
    const at = (r: number, c: number) => field[r * cols + c];
    return (
      at(r0, c0) * (1 - fr) * (1 - fc) +
      at(r0, c0 + 1) * (1 - fr) * fc +
      at(r0 + 1, c0) * fr * (1 - fc) +
      at(r0 + 1, c0 + 1) * fr * fc
    );
  }

  /**
   * Marching squares. Every crossing sits on a grid edge, which has a unique
   * number, so segments are joined into lines by following shared edges.
   */
  function contour(level: number): ContourLine[] {
    // Edge ids: horizontal edge right of node (row, col) is 2 * node, vertical edge below it is 2 * node + 1.
    const links = new Map<number, number[]>();
    const link = (a: number, b: number) => {
      const fromA = links.get(a);
      if (fromA) fromA.push(b);
      else links.set(a, [b]);
      const fromB = links.get(b);
      if (fromB) fromB.push(a);
      else links.set(b, [a]);
    };
    // Nudge exact hits off the level so every crossing is strictly inside an edge.
    const value = (row: number, col: number) => {
      const v = field[row * cols + col] - level;
      return v === 0 ? 1e-9 : v;
    };

    for (let row = 0; row < rows - 1; row++) {
      for (let col = 0; col < cols - 1; col++) {
        const topLeft = value(row, col);
        const topRight = value(row, col + 1);
        const bottomRight = value(row + 1, col + 1);
        const bottomLeft = value(row + 1, col);
        const kind =
          (topLeft > 0 ? 8 : 0) |
          (topRight > 0 ? 4 : 0) |
          (bottomRight > 0 ? 2 : 0) |
          (bottomLeft > 0 ? 1 : 0);
        if (kind === 0 || kind === 15) continue;
        const node = row * cols + col;
        const top = 2 * node;
        const left = 2 * node + 1;
        const right = 2 * (node + 1) + 1;
        const bottom = 2 * (node + cols);
        switch (kind) {
          case 1:
          case 14:
            link(left, bottom);
            break;
          case 2:
          case 13:
            link(bottom, right);
            break;
          case 3:
          case 12:
            link(left, right);
            break;
          case 4:
          case 11:
            link(top, right);
            break;
          case 6:
          case 9:
            link(top, bottom);
            break;
          case 7:
          case 8:
            link(top, left);
            break;
          case 5:
          case 10: {
            // Saddle: the cell's middle decides which corners connect.
            const middleHigh =
              topLeft + topRight + bottomRight + bottomLeft > 0;
            if ((kind === 5) === middleHigh) {
              link(top, left);
              link(bottom, right);
            } else {
              link(top, right);
              link(left, bottom);
            }
            break;
          }
        }
      }
    }

    const position = (edge: number): Point => {
      const node = edge >> 1;
      const row = Math.floor(node / cols);
      const col = node - row * cols;
      const a = value(row, col);
      if (edge % 2 === 0) {
        const t = a / (a - value(row, col + 1));
        return [origin + (col + t) * step, origin + row * step];
      }
      const t = a / (a - value(row + 1, col));
      return [origin + col * step, origin + (row + t) * step];
    };

    const visited = new Set<number>();
    const walk = (start: number): number[] => {
      const edges = [start];
      visited.add(start);
      let current = start;
      for (;;) {
        const next = links.get(current)!.find((edge) => !visited.has(edge));
        if (next === undefined) break;
        visited.add(next);
        edges.push(next);
        current = next;
      }
      return edges;
    };

    const result: ContourLine[] = [];
    const add = (edges: number[], closed: boolean) => {
      const points = edges.map(position);
      if (closed) points.push(points[0]);
      let touchesCanvas = false;
      for (const [x, y] of points) {
        if (x >= 0 && x <= width && y >= 0 && y <= height) {
          touchesCanvas = true;
          break;
        }
      }
      if (touchesCanvas) result.push({ level, points, closed });
    };
    // Open lines end on the border, where an edge has a single neighbour.
    for (const [edge, neighbours] of links) {
      if (neighbours.length === 1 && !visited.has(edge)) add(walk(edge), false);
    }
    for (const edge of links.keys()) {
      if (!visited.has(edge)) add(walk(edge), true);
    }
    return result;
  }

  function enclosingLine(x: number, y: number, level: number): Point[] | null {
    let best: Point[] | null = null;
    let bestArea = Infinity;
    for (const line of contour(level)) {
      if (!line.closed || line.points.length < 8) continue;
      if (!containsPoint(line.points, x, y)) continue;
      const area = ringArea(line.points);
      if (area < bestArea) {
        best = line.points;
        bestArea = area;
      }
    }
    return best ? simplify(best, 0.5) : null;
  }

  function paths(): TerrainPaths {
    const parts = { lines: "", indexLines: "", coast: "", depthLines: "" };
    for (let level = Math.floor(lowest); level <= Math.ceil(highest); level++) {
      for (const line of contour(level)) {
        if (line.points.length < 4) continue;
        const data = toPathData(simplify(line.points, 0.45), line.closed);
        if (level < 0) parts.depthLines += data;
        else if (level === 0) parts.coast += data;
        else if (level % 5 === 0) parts.indexLines += data;
        else parts.lines += data;
      }
    }
    return parts;
  }

  return {
    width,
    height,
    minLevel: Math.floor(lowest),
    maxLevel: Math.ceil(highest),
    heightAt,
    contour,
    enclosingLine,
    paths,
  };
}
