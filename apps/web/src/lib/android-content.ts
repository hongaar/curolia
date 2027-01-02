import { iconPaths } from "@/lib/android-icon";
import {
  allExploreCategories,
  EXPLORE_TEASER_COUNT,
} from "@/lib/explore-registry";
import {
  buildSatelliteStyle,
  HILLSHADE_PAINT,
  HILLSHADE_SOURCE,
} from "@/lib/map-style";
import { nativePageParams } from "@/lib/native-pages";
import { EXPLORE_LAYER_LOOK } from "@/lib/pin-map-explore-layer";
import { pinRoutePaint } from "@/lib/pin-map-route-layers";
import { pluginList } from "@/plugins/registry";
import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";

/**
 * What the Android app's own screens show that is written in this repository, not in the
 * database: the text pages, the API docs, the plugins with their icons and what the map draws over its tiles. `scripts/generate-android-content.mjs`
 * writes it to a file the app is built with, so the app needs no web page to tell it.
 */
export async function androidContent() {
  return {
    texts: {
      contact: await nativePageParams("contact"),
      privacy: await nativePageParams("privacy"),
      terms: await nativePageParams("terms"),
      "open-source": await nativePageParams("openSource"),
      "delete-account": await nativePageParams("deleteAccount"),
    },
    developers: await nativePageParams("developers"),
    // The native map draws these as they are, so its look is the web map's.
    map: {
      satelliteLabels: buildSatelliteStyle(true),
      terrain: { source: HILLSHADE_SOURCE, paint: HILLSHADE_PAINT },
      route: { light: pinRoutePaint(false), dark: pinRoutePaint(true) },
    },
    // The Explore chips of the plugins, which the map shows for the plugins a person has on.
    explore: {
      teaser: EXPLORE_TEASER_COUNT,
      look: EXPLORE_LAYER_LOOK,
      categories: allExploreCategories().map((category) => ({
        id: category.id,
        label: category.label,
        color: category.color,
        plugin: category.pluginId,
        variant: category.chipVariant,
        icon: iconPaths(category.icon),
        filters: category.contribution.filters,
      })),
    },
    plugins: pluginList
      .filter((plugin) => plugin.implemented)
      .map((plugin) => ({
        id: plugin.id,
        name: plugin.displayName,
        description: plugin.description ?? "Plugin integration.",
        experimental: Boolean(plugin.experimental),
        // The icon as the website draws it; the script that writes the file makes a picture of it.
        icon: renderToStaticMarkup(createElement(plugin.icon, { size: 6 })),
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
