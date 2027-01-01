import { SSR_STATIC_PATHNAMES } from "./ssr-route-paths";

/** Routes served by the entry chunk alone, besides marketing pages. */
const AUTH_PATHNAMES = [
  "/login",
  "/signup",
  "/forgot-password",
  "/reset-password",
  "/confirm-email",
];

const ENTRY_ONLY_PATH_SOURCE = `^(${[...SSR_STATIC_PATHNAMES, ...AUTH_PATHNAMES]
  .filter((pathname) => pathname !== "/")
  .join("|")}|/for/[^/]+|/stories/[^/]+)/?$`;

/**
 * Inline script for `index.html`. Pages behind the app shell need more code than
 * the entry chunk; asking for it here instead of after the entry chunk has run
 * saves a round trip. `/` only needs it when a session is stored.
 */
export function appAreaPreloadScript(hrefs: readonly string[]): string {
  return `(function(){try{
var p=location.pathname;
if(p==="/"){if(!Object.keys(localStorage).some(function(k){return/^sb-.+-auth-token$/.test(k)}))return}
else if(new RegExp(${JSON.stringify(ENTRY_ONLY_PATH_SOURCE)}).test(p))return;
${JSON.stringify(hrefs)}.forEach(function(h){
var l=document.createElement("link"),css=/\\.css$/.test(h);
l.rel=css?"preload":"modulepreload";l.as=css?"style":"script";l.crossOrigin="";l.href=h;
document.head.appendChild(l)})
}catch(e){}})()`;
}

type BundleFile = {
  type: "chunk" | "asset";
  isEntry?: boolean;
  facadeModuleId?: string | null;
  imports?: string[];
  viteMetadata?: { importedCss: Set<string> };
};

/** The lazy app-area chunk with everything it imports, minus the entry chunk. */
export function appAreaAssetHrefs(
  bundle: Record<string, BundleFile>,
): string[] {
  const appArea = Object.keys(bundle).find((fileName) =>
    bundle[fileName]?.facadeModuleId?.endsWith("/src/routes/app-area.tsx"),
  );
  if (!appArea) throw new Error("Missing the app-area chunk in the build.");

  const scripts = new Set<string>();
  const styles = new Set<string>();
  const visit = (fileName: string) => {
    const file = bundle[fileName];
    if (!file || file.isEntry || scripts.has(fileName)) return;
    scripts.add(fileName);
    file.imports?.forEach(visit);
    file.viteMetadata?.importedCss.forEach((css) => styles.add(css));
  };
  visit(appArea);
  return [...scripts, ...styles].map((fileName) => `/${fileName}`);
}
