import { SSR_STATIC_PATHNAMES } from "@/ssr/routes";
import { afterEach, describe, expect, it } from "vitest";

import { appAreaAssetHrefs, appAreaPreloadScript } from "./app-area-preload";

function preloadedHrefs(pathname: string): string[] {
  window.history.replaceState(null, "", pathname);
  // The script is ours and runs the same way from index.html.
  new Function(appAreaPreloadScript(["/assets/app.js", "/assets/app.css"]))();
  return [...document.head.querySelectorAll("link")].map(
    (link) => `${link.rel} ${link.getAttribute("href")}`,
  );
}

describe("appAreaPreloadScript", () => {
  afterEach(() => {
    document.head.innerHTML = "";
    localStorage.clear();
    window.history.replaceState(null, "", "/");
  });

  it.each([
    ...SSR_STATIC_PATHNAMES,
    "/for/travel",
    "/stories/safari-on-the-savannah",
    "/login",
    "/signup/",
  ])("loads nothing extra on %s", (pathname) => {
    expect(preloadedHrefs(pathname)).toEqual([]);
  });

  it.each(["/joram/trip/map", "/joram", "/settings", "/developers/keys"])(
    "preloads the app on %s",
    (pathname) => {
      expect(preloadedHrefs(pathname)).toEqual([
        "modulepreload /assets/app.js",
        "preload /assets/app.css",
      ]);
    },
  );

  it("preloads the app on / for a returning member", () => {
    localStorage.setItem("sb-abc-auth-token", "{}");
    expect(preloadedHrefs("/")).toHaveLength(2);
  });
});

describe("appAreaAssetHrefs", () => {
  it("collects the chunk, its shared chunks and styles, without the entry", () => {
    const css = (...files: string[]) => ({ importedCss: new Set(files) });
    expect(
      appAreaAssetHrefs({
        "assets/index.js": {
          type: "chunk",
          isEntry: true,
          viteMetadata: css("assets/index.css"),
        },
        "assets/app.js": {
          type: "chunk",
          facadeModuleId: "/repo/apps/web/src/routes/app-area.tsx",
          imports: ["assets/index.js", "assets/maplibre.js"],
          viteMetadata: css("assets/app.css"),
        },
        "assets/maplibre.js": {
          type: "chunk",
          viteMetadata: css("assets/maplibre.css"),
        },
      }),
    ).toEqual([
      "/assets/app.js",
      "/assets/maplibre.js",
      "/assets/maplibre.css",
      "/assets/app.css",
    ]);
  });
});
