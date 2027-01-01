import react from "@vitejs/plugin-react";
import fs from "node:fs";
import path from "node:path";
import { defineConfig, type Plugin } from "vite";
import { VitePWA } from "vite-plugin-pwa";

import { resolveAppVersion } from "../../scripts/resolve-app-version.ts";
import {
  appAreaAssetHrefs,
  appAreaPreloadScript,
} from "./src/ssr/app-area-preload";
import { buildSsrNavigateFallbackDenylist } from "./src/ssr/ssr-route-paths";

const SSR_NAVIGATE_FALLBACK_DENYLIST = buildSsrNavigateFallbackDenylist();

const repoRoot = path.resolve(__dirname, "../..");
const appVersion = resolveAppVersion();
const appAssetsConfig = JSON.parse(
  fs.readFileSync(
    path.resolve(repoRoot, "packages", "brand", "app-assets.config.json"),
    "utf8",
  ),
);

const e2eMode = process.env.VITE_E2E === "1";

function preloadAppArea(): Plugin {
  return {
    name: "curolia:preload-app-area",
    apply: "build",
    transformIndexHtml: {
      order: "post",
      // Ahead of the stylesheets: an inline script waits for those above it.
      handler: (html, { bundle }) => {
        if (!bundle) return html;
        const script = appAreaPreloadScript(appAreaAssetHrefs(bundle));
        return html.replace(
          "</title>",
          () => `</title>\n    <script>${script}</script>`,
        );
      },
    },
  };
}

export default defineConfig(({ isSsrBuild }) => ({
  define: {
    "import.meta.env.VITE_APP_VERSION": JSON.stringify(appVersion),
    "import.meta.env.VITE_E2E": JSON.stringify(e2eMode ? "1" : ""),
  },
  plugins: [
    react(),
    preloadAppArea(),
    VitePWA({
      registerType: "autoUpdate",
      includeAssets: ["icon.png", "logo.svg", "logo-dark.svg"],
      manifest: {
        name: appAssetsConfig.web.name,
        short_name: appAssetsConfig.web.shortName,
        description: appAssetsConfig.web.description,
        theme_color: appAssetsConfig.web.themeColor,
        background_color: appAssetsConfig.web.backgroundColor,
        display: "standalone",
        scope: "/",
        start_url: "/",
        icons: [
          {
            src: "/icon.png",
            sizes: "714x714",
            type: "image/png",
            purpose: "any",
          },
          {
            src: "/icon.png",
            sizes: "714x714",
            type: "image/png",
            purpose: "maskable",
          },
        ],
      },
      workbox: {
        // Only the native apps load it.
        // Nor the content editor, which only its editors open.
        globIgnores: ["**/location-button-*.js", "admin/**"],
        cleanupOutdatedCaches: true,
        sourcemap: true,
        navigateFallbackDenylist: SSR_NAVIGATE_FALLBACK_DENYLIST,
        runtimeCaching: [
          {
            // Only cache same-origin assets. Cross-origin images (e.g. Supabase
            // storage) must not be cached as opaque responses — that breaks
            // later CORS-mode fetches (card covers with crossOrigin).
            urlPattern: ({ request, sameOrigin }) =>
              sameOrigin &&
              (request.destination === "script" ||
                request.destination === "style" ||
                request.destination === "image" ||
                request.destination === "font"),
            handler: "StaleWhileRevalidate",
            options: {
              cacheName: "static-assets",
              expiration: {
                maxEntries: 128,
                maxAgeSeconds: 60 * 60 * 24 * 14,
              },
            },
          },
        ],
      },
    }),
  ],
  build: {
    // Releases only: upload-source-maps.sh sends them to Bugsink and deletes them before the
    // deploy. "hidden" leaves out the comment that would point browsers to them.
    sourcemap:
      process.env.SOURCE_MAPS === "1" && !isSsrBuild ? "hidden" : false,
    rolldownOptions: {
      output: {
        codeSplitting: {
          groups: [
            // Changes far less often than the app, so returning visitors keep
            // it cached across deploys.
            { name: "maplibre", test: /node_modules[\\/]maplibre-gl[\\/]/ },
          ],
        },
      },
    },
  },
  // Bundle all dependencies into dist-ssr so Vercel Functions do not rely on
  // hoisted node_modules paths (e.g. react-router-dom/dist/index.js).
  ssr: {
    noExternal: true,
  },
  resolve: {
    alias: {
      "@": path.resolve(__dirname, "./src"),
      // npm hoists workspace packages to the repo root; Vite’s root is apps/web only.
      "@curolia/plugin-contract": path.resolve(
        repoRoot,
        "packages/plugin-contract/src/index.ts",
      ),
      "@curolia/services": path.resolve(repoRoot, "packages/services/src"),
      "@curolia/plugin-google-photos": path.resolve(
        repoRoot,
        "packages/plugins/google-photos/src/index.ts",
      ),
      // Before the package itself, whose alias would take this address too.
      "@curolia/plugin-commons/logo-mark": path.resolve(
        repoRoot,
        "packages/plugins/commons/src/commons-logo-mark.tsx",
      ),
      "@curolia/plugin-commons": path.resolve(
        repoRoot,
        "packages/plugins/commons/src/index.ts",
      ),
      "@curolia/plugin-flickr": path.resolve(
        repoRoot,
        "packages/plugins/flickr/src/index.ts",
      ),
      "@curolia/plugin-ical": path.resolve(
        repoRoot,
        "packages/plugins/ical/src/index.ts",
      ),
      "@curolia/plugin-oauth": path.resolve(
        repoRoot,
        "packages/plugins/oauth/src/index.ts",
      ),
      "@curolia/plugin-wikidata": path.resolve(
        repoRoot,
        "packages/plugins/wikidata/src/index.ts",
      ),
    },
  },
  server: {
    host: true,
    // The content editor shows its preview page in a frame without an origin.
    cors: { origin: [/^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/, "null"] },
    fs: {
      allow: [repoRoot],
    },
  },
}));
