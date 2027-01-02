/** The Android app draws the same line (`RouteCurve.kt`, with these test cases), so change both together. */
export type LngLatPair = [number, number];
type Point = { x: number; y: number };

/**
 * The most the line may turn between two of its points, in degrees. A fixed
 * number of points for each leg shows corners once a long leg is zoomed in.
 */
const MAX_BEND = 4;
/** Ends the halving of a leg at a point where the line has no direction. */
const MAX_HALVINGS = 8;
/** How far the line between only two pins bends, as a share of its length. */
const SINGLE_LEG_BEND = 0.12;

/** How wide the line turns where a trip goes straight back, next to 1 for going straight on. */
const SHARP_TURN = 0.8;
/** Below this, the two legs at a stop run over each other. */
const STRAIGHT_BACK = 1e-6;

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
 * The Bézier handles on both sides of a stop. They point halfway between the
 * two legs, and stay long however sharp the turn is, so the line goes around a
 * stop where the trip turns back in a round loop. Beside a shorter leg a handle
 * is shorter, so the line stays close to both.
 */
function handles(
  before: Point,
  stop: Point,
  after: Point,
): { arrive: Point; leave: Point } {
  const legIn = distance(before, stop);
  const legOut = distance(stop, after);
  const inX = (stop.x - before.x) / legIn;
  const inY = (stop.y - before.y) / legIn;
  let x = inX + (after.x - stop.x) / legOut;
  let y = inY + (after.y - stop.y) / legOut;
  let size = Math.hypot(x, y);
  const roundness = SHARP_TURN + ((1 - SHARP_TURN) * size) / 2;
  if (size < STRAIGHT_BACK) {
    // There is no halfway direction, so always turn to the same side.
    [x, y, size] = [inY, -inX, 1];
  }
  const a = Math.sqrt(legIn);
  const b = Math.sqrt(legOut);
  const scale = (2 * roundness) / (3 * (a + b) * size);
  const back = -legIn * b * scale;
  const ahead = legOut * a * scale;
  return {
    arrive: { x: stop.x + x * back, y: stop.y + y * back },
    leave: { x: stop.x + x * ahead, y: stop.y + y * ahead },
  };
}

function turn(a: Point, b: Point, c: Point): number {
  const inX = b.x - a.x;
  const inY = b.y - a.y;
  const outX = c.x - b.x;
  const outY = c.y - b.y;
  return Math.abs(
    Math.atan2(inX * outY - inY * outX, inX * outX + inY * outY) / toRad,
  );
}

/**
 * Adds the points between the two ends of a Bézier curve: many where it turns,
 * few where it is nearly straight.
 */
function addCurve(
  line: LngLatPair[],
  [start, leave, arrive, end]: [Point, Point, Point, Point],
  halvings: number,
): void {
  const bend = turn(start, leave, arrive) + turn(leave, arrive, end);
  if (halvings === 0 || bend <= MAX_BEND) return;

  const middle = (a: Point, b: Point): Point => ({
    x: (a.x + b.x) / 2,
    y: (a.y + b.y) / 2,
  });
  const a = middle(start, leave);
  const b = middle(leave, arrive);
  const c = middle(arrive, end);
  const ab = middle(a, b);
  const bc = middle(b, c);
  const half = middle(ab, bc);
  addCurve(line, [start, a, ab, half], halvings - 1);
  line.push(unproject(half));
  addCurve(line, [half, bc, c, end], halvings - 1);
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

  const turns = points.map((stop, i) => {
    const before = points[i - 1];
    const after = points[i + 1];
    return before && after && handles(before, stop, after);
  });

  for (let i = 0; i < points.length - 1; i += 1) {
    const start = points[i]!;
    const end = points[i + 1]!;

    let leave = turns[i]?.leave;
    let arrive = turns[i + 1]?.arrive;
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

    addCurve(line, [start, leave, arrive, end], MAX_HALVINGS);
    line.push(route[i + 1]!);
  }
  return line;
}
