// Copies the content editor (Sveltia CMS) from node_modules to public/admin/vendor,
// so /admin is served by us and not by a CDN.
import { cpSync, mkdirSync, rmSync } from "node:fs";
import { createRequire } from "node:module";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const require = createRequire(import.meta.url);
const source = join(dirname(require.resolve("@sveltia/cms")), "../dist");
const target = join(
  dirname(fileURLToPath(import.meta.url)),
  "../public/admin/vendor",
);

rmSync(target, { recursive: true, force: true });
mkdirSync(target, { recursive: true });
cpSync(source, target, {
  recursive: true,
  // The page loads the classic script; leave out the module build and the maps.
  filter: (file) => !file.endsWith(".map") && !file.endsWith(".mjs"),
});
console.log(`Copied the content editor to ${target}`);
