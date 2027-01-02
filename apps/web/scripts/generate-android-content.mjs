#!/usr/bin/env node
// Writes what the Android app's own screens show from this repository (text pages, API docs,
// plugins) to a file in the app's assets, and the plugins' icons as pictures beside it. Vite loads the web app's own code for it, so the
// words are the website's.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import sharp from "sharp";
import { createServer } from "vite";

const webRoot = path.resolve(
  path.dirname(fileURLToPath(import.meta.url)),
  "..",
);
const out = path.resolve(
  webRoot,
  "../mobile/android/app/src/main/assets/content.json",
);

/** The plugins' icons as pictures, by plugin id, which the app's plugins list shows. */
const icons = path.resolve(path.dirname(out), "plugin-icons");

/** Large enough for the 40 dp the app draws an icon at on the sharpest screens. */
const ICON_PIXELS = 160;

/**
 * The drawing in what the website renders for a plugin's icon: its own SVG, or the SVG file
 * its picture names. A drawing in the color of the text around it (`currentColor`) is made
 * black and marked `tint`, so the app can color it for the light and the dark theme.
 */
function iconDrawing(markup) {
  const file = markup.match(/<img[^>]*src="([^"]+)"/)?.[1];
  let svg = file
    ? fs.readFileSync(
        file.startsWith("file:")
          ? fileURLToPath(file)
          : path.join(
              file.startsWith("/@fs/") ? "/" : webRoot,
              file.replace(/^\/@fs\//, "").split("?")[0],
            ),
        "utf8",
      )
    : markup.match(/<svg[\s\S]*<\/svg>/)?.[0];
  if (!svg) throw new Error(`No drawing in a plugin's icon: ${markup}`);
  // A drawing with colors of its own keeps them.
  const tint = svg.includes("currentColor") && !/(fill|stroke)="#/.test(svg);
  svg = svg
    .replaceAll("currentColor", "#000")
    .replace(/(<svg[^>]*?)\swidth="100%"/, "$1")
    .replace(/(<svg[^>]*?)\sheight="100%"/, "$1");
  if (!/<svg[^>]*xmlns=/.test(svg))
    svg = svg.replace("<svg", '<svg xmlns="http://www.w3.org/2000/svg"');
  return { svg, tint };
}

const server = await createServer({
  root: webRoot,
  appType: "custom",
  logLevel: "warn",
  server: { middlewareMode: true, ws: false, hmr: false },
  optimizeDeps: { noDiscovery: true, include: [] },
  plugins: [
    {
      // The site's build bundles every package for Vercel. Here Node loads the packages itself,
      // and only the repository's own code, which is TypeScript, goes through Vite.
      name: "curolia:own-code-only",
      enforce: "post",
      config(config) {
        config.ssr = { ...config.ssr, noExternal: [/^@curolia\//] };
      },
    },
  ],
});
try {
  const { androidContent } = await server.ssrLoadModule(
    "/src/lib/android-content.ts",
  );
  const content = await androidContent();
  fs.mkdirSync(path.dirname(out), { recursive: true });
  fs.rmSync(icons, { recursive: true, force: true });
  fs.mkdirSync(icons);
  for (const plugin of content.plugins) {
    const { svg, tint } = iconDrawing(plugin.icon);
    await sharp(Buffer.from(svg), { density: 300 })
      .resize(ICON_PIXELS, ICON_PIXELS, {
        fit: "contain",
        background: { r: 0, g: 0, b: 0, alpha: 0 },
      })
      .png()
      .toFile(path.join(icons, `${plugin.id}.png`));
    delete plugin.icon;
    plugin.tint = tint;
  }
  fs.writeFileSync(out, JSON.stringify(content));
  console.log(`generated ${path.relative(webRoot, out)}`);
} finally {
  await server.close();
}
