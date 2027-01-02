import { nativePageParams } from "@/lib/native-pages";
import { pluginList } from "@/plugins/registry";
import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";

/**
 * What the Android app's own screens show that is written in this repository, not in the
 * database: the text pages, the API docs and the plugins with their icons. `scripts/generate-android-content.mjs`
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
