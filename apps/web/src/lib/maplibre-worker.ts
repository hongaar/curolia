/**
 * MapLibre cannot locate its worker once Vite/Rolldown has bundled it, so pass
 * the URL explicitly. GeoJSON `lineMetrics` (required for `line-gradient` route
 * lines) is computed in that worker.
 */
import { setWorkerUrl } from "maplibre-gl";
import maplibreWorkerUrl from "maplibre-gl/dist/maplibre-gl-worker.mjs?worker&url";

setWorkerUrl(maplibreWorkerUrl);
