export type LngLatPair = [number, number];
type Point = { x: number; y: number };

const STEPS_PER_LEG = 16;
/** How far the line between only two pins bends, as a share of its length. */
const SINGLE_LEG_BEND = 0.12;

const toRad = Math.PI / 180;

/** Curves are drawn in the map's own (Mercator) plane, so they look even on screen. */
function project([lng, lat]: LngLatPair): Point {
  return {
    x: lng,
    y: Math.log(Math.tan(Math.PI / 4 + (lat * toRad) / 2)) / toRad,
  };
}

function unproject({ x, y }: Point): LngLatPair {
  return [x, (2 * Math.atan(Math.exp(y * toRad)) - Math.PI / 2) / toRad];
}

function mix(...parts: Array<[Point, number]>): Point {
  return {
    x: parts.reduce((sum, [point, weight]) => sum + point.x * weight, 0),
    y: parts.reduce((sum, [point, weight]) => sum + point.y * weight, 0),
  };
}

function distance(a: Point, b: Point): number {
  return Math.hypot(b.x - a.x, b.y - a.y);
}

/**
 * The Bézier handle that leaves `from` towards `to`, coming from `before`.
 * Centripetal Catmull-Rom: a short leg beside a long one makes no loops.
 */
function handle(before: Point, from: Point, to: Point): Point {
  const a = Math.sqrt(distance(before, from));
  const b = Math.sqrt(distance(from, to));
  const scale = 1 / (3 * a * (a + b));
  return mix(
    [to, a * a * scale],
    [before, -b * b * scale],
    [from, (2 * a * a + 3 * a * b + b * b) * scale],
  );
}

/** One smooth line that passes through every stop, in the order given. */
export function curveThroughStops(stops: LngLatPair[]): LngLatPair[] {
  const route = stops.filter(
    ([lng, lat], i) =>
      i === 0 || lng !== stops[i - 1]![0] || lat !== stops[i - 1]![1],
  );
  if (route.length < 2) return [];

  const points = route.map(project);
  const line: LngLatPair[] = [route[0]!];

  for (let i = 0; i < points.length - 1; i += 1) {
    const start = points[i]!;
    const end = points[i + 1]!;
    const before = points[i - 1];
    const after = points[i + 2];

    let leave = before && handle(before, start, end);
    let arrive = after && handle(after, end, start);
    if (!leave && !arrive) {
      const bend = (SINGLE_LEG_BEND * 4) / 3;
      const side = {
        x: -(end.y - start.y) * bend,
        y: (end.x - start.x) * bend,
      };
      leave = mix([start, 2 / 3], [end, 1 / 3], [side, 1]);
      arrive = mix([start, 1 / 3], [end, 2 / 3], [side, 1]);
    }
    leave ??= mix([start, 0.5], [arrive!, 0.5]);
    arrive ??= mix([end, 0.5], [leave, 0.5]);

    for (let step = 1; step < STEPS_PER_LEG; step += 1) {
      const t = step / STEPS_PER_LEG;
      const u = 1 - t;
      line.push(
        unproject(
          mix(
            [start, u * u * u],
            [leave, 3 * u * u * t],
            [arrive, 3 * u * t * t],
            [end, t * t * t],
          ),
        ),
      );
    }
    line.push(route[i + 1]!);
  }
  return line;
}
