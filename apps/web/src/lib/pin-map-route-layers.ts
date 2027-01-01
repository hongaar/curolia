import { curveThroughStops, type LngLatPair } from "@/lib/pin-map-route-curve";
import { orderedPinTravelSequence } from "@/lib/pin-sequence";
import type { PinWithTags } from "@/lib/pin-with-tags";
import type {
  GeoJSONSource,
  LineLayerSpecification,
  Map as MaplibreMap,
} from "maplibre-gl";

export const PIN_ROUTE_SOURCE_ID = "curolia-pin-route";
export const PIN_ROUTE_LAYER_ID = "curolia-pin-route-dots";

/** The orange of the dotted route on the public pages (`--orange` in `packages/site`). */
const ROUTE_COLOR = "#e0662a";
const ROUTE_COLOR_ON_DARK = "#f0803c";
const ROUTE_DOT_SIZE = 4;

/** The line through the dated pins, in order of days; empty without two places. */
export function buildPinRoute(pins: PinWithTags[]): LngLatPair[] {
  return curveThroughStops(
    orderedPinTravelSequence(pins).map((pin) => [pin.lng, pin.lat]),
  );
}

export function isMapStyleReady(map: MaplibreMap): boolean {
  if (!map.style) return false;
  return map.isStyleLoaded() === true;
}

/** Retry `tryRun` until it returns true or the 1s cap elapses (style swap, tab restore). */
export function scheduleWhenMapStyleReady(
  map: MaplibreMap,
  tryRun: () => boolean,
): void {
  if (tryRun()) return;

  let finished = false;
  const retry = () => {
    if (finished) return;
    if (tryRun()) finish();
  };

  let shortDelay = 0;
  let longDelay = 0;

  const finish = () => {
    if (finished) return;
    finished = true;
    map.off("style.load", retry);
    map.off("load", retry);
    map.off("idle", retry);
    window.clearTimeout(shortDelay);
    window.clearTimeout(longDelay);
  };

  map.on("style.load", retry);
  map.on("load", retry);
  map.on("idle", retry);
  requestAnimationFrame(retry);
  requestAnimationFrame(() => requestAnimationFrame(retry));
  shortDelay = window.setTimeout(retry, 50);
  longDelay = window.setTimeout(() => {
    retry();
    finish();
  }, 1_000);
}

/** The route each source shows, so that a sync for another reason does not load it again. */
const shownRoutes = new WeakMap<object, LngLatPair[]>();

function ensureRouteSource(map: MaplibreMap, route: LngLatPair[]): void {
  const existing = map.getSource(PIN_ROUTE_SOURCE_ID) as
    GeoJSONSource | undefined;
  if (existing && shownRoutes.get(existing) === route) return;

  const data: GeoJSON.Feature = {
    type: "Feature",
    properties: {},
    geometry: { type: "LineString", coordinates: route },
  };
  if (existing) existing.setData(data);
  else map.addSource(PIN_ROUTE_SOURCE_ID, { type: "geojson", data });
  shownRoutes.set(map.getSource(PIN_ROUTE_SOURCE_ID)!, route);
}

function removeRouteLayer(map: MaplibreMap): void {
  if (map.getLayer(PIN_ROUTE_LAYER_ID)) map.removeLayer(PIN_ROUTE_LAYER_ID);
  if (map.getSource(PIN_ROUTE_SOURCE_ID)) {
    map.removeSource(PIN_ROUTE_SOURCE_ID);
  }
}

/** Dots are the round caps of dashes without length. */
export function pinRoutePaint(
  darkBasemap: boolean,
): NonNullable<LineLayerSpecification["paint"]> {
  return {
    "line-color": darkBasemap ? ROUTE_COLOR_ON_DARK : ROUTE_COLOR,
    "line-dasharray": [0, 2.25],
    "line-width": ROUTE_DOT_SIZE,
  };
}

function ensureRouteLayer(map: MaplibreMap, darkBasemap: boolean): void {
  const paint = pinRoutePaint(darkBasemap);
  if (!map.getLayer(PIN_ROUTE_LAYER_ID)) {
    // Above the full basemap stack — inserting before the first symbol layer
    // buries routes under later road/line layers on vector styles (Liberty, etc.).
    map.addLayer({
      id: PIN_ROUTE_LAYER_ID,
      type: "line",
      source: PIN_ROUTE_SOURCE_ID,
      layout: { "line-cap": "round", "line-join": "round" },
      paint,
    });
    return;
  }
  map.moveLayer(PIN_ROUTE_LAYER_ID);
  map.setPaintProperty(PIN_ROUTE_LAYER_ID, "line-color", paint["line-color"]);
}

export type PinRouteSyncOptions = {
  show: boolean;
  route: LngLatPair[];
  darkBasemap?: boolean;
};

export function syncPinRouteLayers(
  map: MaplibreMap,
  options: PinRouteSyncOptions,
): boolean {
  if (!isMapStyleReady(map)) return false;

  if (!options.show || options.route.length === 0) {
    removeRouteLayer(map);
    return true;
  }

  ensureRouteSource(map, options.route);
  ensureRouteLayer(map, options.darkBasemap === true);
  map.triggerRepaint();
  return true;
}
