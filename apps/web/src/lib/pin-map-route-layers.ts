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
const ROUTE_ACTIVE_DOT_SIZE = 6;

export type PinRouteSegment = {
  fromId: string;
  toId: string;
  coordinates: [number, number][];
};

export function buildPinRouteSegments(pins: PinWithTags[]): PinRouteSegment[] {
  const sequence = orderedPinTravelSequence(pins);
  const segments: PinRouteSegment[] = [];
  for (let i = 0; i < sequence.length - 1; i += 1) {
    const from = sequence[i]!;
    const to = sequence[i + 1]!;
    segments.push({
      fromId: from.id,
      toId: to.id,
      coordinates: [
        [from.lng, from.lat],
        [to.lng, to.lat],
      ],
    });
  }
  return segments;
}

function segmentsGeoJson(
  segments: PinRouteSegment[],
): GeoJSON.FeatureCollection {
  return {
    type: "FeatureCollection",
    features: segments.map((segment, index) => ({
      type: "Feature",
      id: index,
      properties: {
        fromId: segment.fromId,
        toId: segment.toId,
      },
      geometry: {
        type: "LineString",
        coordinates: segment.coordinates,
      },
    })),
  };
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

function ensureGeoJsonSource(
  map: MaplibreMap,
  sourceId: string,
  data: GeoJSON.FeatureCollection,
): void {
  const existing = map.getSource(sourceId) as GeoJSONSource | undefined;
  if (existing) {
    existing.setData(data);
    return;
  }
  map.addSource(sourceId, {
    type: "geojson",
    data,
  });
}

function removeRouteLayer(map: MaplibreMap): void {
  if (map.getLayer(PIN_ROUTE_LAYER_ID)) map.removeLayer(PIN_ROUTE_LAYER_ID);
  if (map.getSource(PIN_ROUTE_SOURCE_ID)) {
    map.removeSource(PIN_ROUTE_SOURCE_ID);
  }
}

/** Dots are the round caps of dashes without length; the open pin's are larger. */
export function pinRoutePaint(
  selectedPinId: string | null,
  darkBasemap: boolean,
): NonNullable<LineLayerSpecification["paint"]> {
  return {
    "line-color": darkBasemap ? ROUTE_COLOR_ON_DARK : ROUTE_COLOR,
    "line-dasharray": [0, 2.25],
    "line-width": selectedPinId
      ? [
          "case",
          [
            "any",
            ["==", ["get", "fromId"], selectedPinId],
            ["==", ["get", "toId"], selectedPinId],
          ],
          ROUTE_ACTIVE_DOT_SIZE,
          ROUTE_DOT_SIZE,
        ]
      : ROUTE_DOT_SIZE,
  };
}

function ensureRouteLayer(
  map: MaplibreMap,
  selectedPinId: string | null,
  darkBasemap: boolean,
): void {
  const paint = pinRoutePaint(selectedPinId, darkBasemap);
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
  map.setPaintProperty(PIN_ROUTE_LAYER_ID, "line-width", paint["line-width"]);
}

export type PinRouteSyncOptions = {
  show: boolean;
  segments: PinRouteSegment[];
  selectedPinId: string | null;
  darkBasemap?: boolean;
};

export function syncPinRouteLayers(
  map: MaplibreMap,
  options: PinRouteSyncOptions,
): boolean {
  if (!isMapStyleReady(map)) return false;

  if (!options.show || options.segments.length === 0) {
    removeRouteLayer(map);
    return true;
  }

  ensureGeoJsonSource(
    map,
    PIN_ROUTE_SOURCE_ID,
    segmentsGeoJson(options.segments),
  );
  ensureRouteLayer(map, options.selectedPinId, options.darkBasemap === true);
  map.triggerRepaint();
  return true;
}

/** Retry route sync until the style is ready (e.g. after setStyle or while covered). */
export function schedulePinRouteSync(
  map: MaplibreMap,
  getOptions: () => PinRouteSyncOptions,
): void {
  const trySync = (): boolean => syncPinRouteLayers(map, getOptions());

  scheduleWhenMapStyleReady(map, trySync);
}
