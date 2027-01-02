#!/usr/bin/env node
// Writes what the Android app's own screens show from this repository (text pages, API docs,
// plugins) to a file in the app's assets. Vite loads the web app's own code for it, so the
// words are the website's.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { createServer } from "vite";

const webRoot = path.resolve(
  path.dirname(fileURLToPath(import.meta.url)),
  "..",
);
const out = path.resolve(
  webRoot,
  "../mobile/android/app/src/main/assets/content.json",
);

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
  fs.mkdirSync(path.dirname(out), { recursive: true });
  fs.writeFileSync(out, JSON.stringify(await androidContent()));
  console.log(`generated ${path.relative(webRoot, out)}`);
} finally {
  await server.close();
}
