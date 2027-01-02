import {
  buildSatelliteStyle,
  HILLSHADE_PAINT,
  HILLSHADE_SOURCE,
} from "@/lib/map-style";
import { nativePageParams } from "@/lib/native-pages";
import { pinRoutePaint } from "@/lib/pin-map-route-layers";
import { pluginList } from "@/plugins/registry";

/**
 * What the Android app's own screens show that is written in this repository, not in the
 * database: the text pages, the API docs, the plugins and what the map draws over its tiles. `scripts/generate-android-content.mjs`
 * writes it to a file the app is built with, so the app needs no web page to tell it.
 */
export async function androidContent() {
  return {
    texts: {
      contact: await nativePageParams("contact"),
      privacy: await nativePageParams("privacy"),
      terms: await nativePageParams("terms"),
      "open-source": await nativePageParams("openSource"),
    },
    developers: await nativePageParams("developers"),
    // The native map draws these as they are, so its look is the web map's.
    map: {
      satelliteLabels: buildSatelliteStyle(true),
      terrain: { source: HILLSHADE_SOURCE, paint: HILLSHADE_PAINT },
      route: { light: pinRoutePaint(false), dark: pinRoutePaint(true) },
    },
    plugins: pluginList
      .filter((plugin) => plugin.implemented)
      .map((plugin) => ({
        id: plugin.id,
        name: plugin.displayName,
        description: plugin.description ?? "Plugin integration.",
        experimental: Boolean(plugin.experimental),
        // The plugin's own part of a map's settings, for plugins that have one.
        mapSettings: plugin.MapSettingsPanel
          ? {
              title:
                plugin.contributions?.mapSettings?.title ?? plugin.displayName,
              description: plugin.description ?? "Plugin map settings.",
            }
          : null,
      })),
  };
}
