#!/usr/bin/env node
// Lists the software Curolia is built with, for the licenses page, from what each part really uses:
// the website's packages in node_modules, the Android app's list (written by Gradle), the iOS app's
// Podfile.lock and the imports of the Edge Functions. Writes src/generated/licenses.gen.ts and the
// full license texts in public/licenses.txt. It stops when it meets software it knows no license of.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

/** @typedef {{ name: string; version?: string; licenses: string; repository?: string }} Entry */

const scriptsDir = path.dirname(fileURLToPath(import.meta.url));
const webRoot = path.resolve(scriptsDir, "..");
const repoRoot = path.resolve(webRoot, "../..");
const textsDir = path.join(scriptsDir, "license-texts");
const androidRoot = path.join(repoRoot, "apps/mobile/android");

/** Software that is not in node_modules, or not with this license. */
const KNOWN = {
  "Faculty Glyphic": {
    licenses: "OFL-1.1",
    repository: "https://github.com/DylanYoungKoto/FacultyGlyphic",
  },
  Caveat: {
    licenses: "OFL-1.1",
    repository: "https://github.com/googlefonts/caveat",
  },
  "Twemoji (country flags)": {
    licenses: "CC-BY-4.0",
    repository: "https://github.com/jdecked/twemoji",
  },
  // The browser loads the names of the emoji from it.
  "emojibase-data": {
    licenses: "MIT",
    repository: "https://github.com/milesj/emojibase",
  },
  postgres: {
    licenses: "Unlicense",
    repository: "https://github.com/porsager/postgres",
  },
  fflate: {
    licenses: "MIT",
    repository: "https://github.com/101arrowz/fflate",
  },
  IONGeolocationLib: {
    licenses: "MIT",
    repository: "https://github.com/ionic-team/ion-ios-geolocation",
  },
};

/** What the website loads that is not one of its packages. */
const WEBSITE_EXTRAS = [
  "Faculty Glyphic",
  "Caveat",
  "Twemoji (country flags)",
  "emojibase-data",
];

/** The texts of software that is not in node_modules, and whose they are. */
const TEXTS = [
  [
    "The Android app's libraries under Apache-2.0",
    path.join(textsDir, "Apache-2.0.txt"),
  ],
  ["MapLibre Native (Android app)", path.join(textsDir, "maplibre-native.txt")],
  [
    "IONGeolocationLib and ion-android-native-islands (Android and iOS apps)",
    path.join(textsDir, "ionic.txt"),
  ],
  ["Protocol Buffers (Android app)", path.join(textsDir, "protobuf.txt")],
  [
    "Faculty Glyphic",
    path.join(androidRoot, "licenses/FacultyGlyphic-OFL.txt"),
  ],
  ["Caveat", path.join(textsDir, "caveat.txt")],
  ["emojibase-data", path.join(textsDir, "emojibase-data.txt")],
  ["postgres", path.join(textsDir, "postgres.txt")],
  ["fflate", path.join(textsDir, "fflate.txt")],
];

/** @param {string} file */
const readJson = (file) => JSON.parse(fs.readFileSync(file, "utf8"));

/** @param {unknown} repository */
function repositoryPage(repository) {
  const raw =
    typeof repository === "string"
      ? repository
      : /** @type {{ url?: string } | undefined} */ (repository)?.url;
  if (!raw) return undefined;
  const address = raw
    .trim()
    .replace(/^github:/, "https://github.com/")
    .replace(/^git\+/, "")
    .replace(/^git@github\.com:/, "https://github.com/")
    .replace(/^(ssh:\/\/git@|git:\/\/)/, "https://")
    .replace(/\.git$/, "");
  if (/^https?:\/\//.test(address)) return address;
  return /^[\w.-]+\/[\w.-]+$/.test(address)
    ? `https://github.com/${address}`
    : undefined;
}

/** The folder Node.js would load a package from. @param {string} name @param {string} from */
function packageFolder(name, from) {
  for (let dir = from; ; dir = path.dirname(dir)) {
    const folder = path.join(dir, "node_modules", name);
    if (fs.existsSync(path.join(folder, "package.json"))) {
      return fs.realpathSync(folder);
    }
    if (dir === path.dirname(dir)) return undefined;
  }
}

/** All packages a package needs to run, with the package itself. @param {string[]} roots */
function packagesOf(roots) {
  /** @type {Map<string, any>} */
  const found = new Map();
  const queue = [...roots];
  for (let folder = queue.pop(); folder; folder = queue.pop()) {
    if (found.has(folder)) continue;
    const about = readJson(path.join(folder, "package.json"));
    found.set(folder, about);
    for (const name of Object.keys({
      ...about.dependencies,
      ...about.peerDependencies,
    })) {
      // Optional packages are parts for Node.js, or used only when something else brings them.
      if (
        about.optionalDependencies?.[name] ||
        about.peerDependenciesMeta?.[name]?.optional
      ) {
        continue;
      }
      const needed = packageFolder(name, folder);
      if (!needed) {
        throw new Error(`${about.name} needs ${name}, which is not installed.`);
      }
      queue.push(needed);
    }
  }
  return found;
}

/** @param {string} folder */
function licenseText(folder) {
  const file = fs
    .readdirSync(folder)
    .filter((name) => /^(licen[sc]e|copying|unlicense)([.-]|$)/i.test(name))
    .sort()[0];
  return file && fs.statSync(path.join(folder, file)).isFile()
    ? fs.readFileSync(path.join(folder, file), "utf8").trim()
    : undefined;
}

/** @param {string} name @param {any} about @returns {Entry} */
function packageEntry(name, about) {
  const license =
    typeof about.license === "string"
      ? about.license
      : (about.license?.type ??
        about.licenses?.map((/** @type {any} */ one) => one.type).join(" OR "));
  if (!license) throw new Error(`${name} names no license.`);
  const repository = repositoryPage(about.repository);
  return {
    name,
    version: about.version,
    licenses: license,
    ...(repository ? { repository } : {}),
  };
}

/** @param {string} name @returns {Entry} */
function knownEntry(name) {
  const known = KNOWN[/** @type {keyof typeof KNOWN} */ (name)];
  if (!known) {
    throw new Error(
      `No license is known for ${name}. Look it up and add it to KNOWN in generate-licenses.mjs.`,
    );
  }
  return { name, ...known };
}

/** @param {Entry[]} entries */
function sorted(entries) {
  const unique = new Map(
    entries.map((one) => [`${one.name}@${one.version}`, one]),
  );
  return [...unique.values()].sort(
    (a, b) =>
      a.name.localeCompare(b.name) ||
      (a.version ?? "").localeCompare(b.version ?? ""),
  );
}

/** @param {string} dir @returns {string[]} */
function sourceFiles(dir) {
  return fs.readdirSync(dir, { withFileTypes: true }).flatMap((item) => {
    if (item.name === "node_modules") return [];
    const full = path.join(dir, item.name);
    if (item.isDirectory()) return sourceFiles(full);
    return /(?<!\.test)\.tsx?$/.test(item.name) ? [full] : [];
  });
}

const websitePackages = packagesOf([webRoot]);
// The page editor at /admin is copied from a development package, and the service worker is
// built by one from Workbox's modules.
const editor = packageFolder("@sveltia/cms", webRoot);
const pwa = packageFolder("vite-plugin-pwa", webRoot);
const workbox = pwa && packageFolder("workbox-build", pwa);
if (!editor || !workbox) throw new Error("The page editor or Workbox moved.");
for (const [folder, about] of packagesOf([editor])) {
  websitePackages.set(folder, about);
}
for (const [folder, about] of packagesOf([workbox])) {
  if (about.name.startsWith("workbox-") && folder !== workbox) {
    websitePackages.set(folder, about);
  }
}
for (const [folder, about] of websitePackages) {
  // Curolia's own packages, and types, which never reach the browser.
  if (/^@(curolia|types)\//.test(about.name)) websitePackages.delete(folder);
}

const website = sorted([
  ...[...websitePackages.values()].map((about) =>
    packageEntry(about.name, about),
  ),
  ...WEBSITE_EXTRAS.map(knownEntry),
]);

/** @type {Entry[]} */
const android = readJson(
  path.join(androidRoot, "app/src/main/assets/licenses.json"),
);

const podfileLock = fs.readFileSync(
  path.join(repoRoot, "apps/mobile/ios/App/Podfile.lock"),
  "utf8",
);
/** Pods that come from node_modules, by name. */
const podFolders = new Map(
  [...podfileLock.matchAll(/^ {2}(\w+):\n {4}:path: "?([^"\n]+)"?$/gm)].map(
    ([, name, folder]) => [
      name,
      path.resolve(repoRoot, "apps/mobile/ios/App", folder),
    ],
  ),
);
const ios = sorted([
  ...[
    ...podfileLock
      .split("\nDEPENDENCIES:")[0]
      .matchAll(/^ {2}- "?([\w/+-]+) \(([^)]+)\)/gm),
  ].map(([, name, version]) => {
    const folder = podFolders.get(name);
    if (!folder) return { ...knownEntry(name), version };
    const about = readJson(path.join(folder, "package.json"));
    return packageEntry(about.name, about);
  }),
]);

const functionSources = [
  path.join(repoRoot, "packages/api"),
  path.join(repoRoot, "packages/supabase/supabase/functions"),
  ...fs
    .readdirSync(path.join(repoRoot, "packages/plugins"))
    .map((name) => path.join(repoRoot, "packages/plugins", name, "supabase")),
].filter((dir) => fs.existsSync(dir));
const functionPackages = new Map(
  functionSources
    .flatMap(sourceFiles)
    .flatMap((file) => [
      ...fs
        .readFileSync(file, "utf8")
        .matchAll(
          /["'](?:npm|jsr):\/?((?:@[\w.-]+\/)?[\w.-]+)(?:@([\w.^~-]+))?[^"']*["']/g,
        ),
    ])
    .map(([, name, version]) => [name, version]),
);
const server = sorted(
  [...functionPackages].map(([name, version]) => {
    if (name in KNOWN) return { ...knownEntry(name), version };
    const folder = packageFolder(name, webRoot);
    if (!folder) return knownEntry(name);
    return {
      ...packageEntry(name, readJson(path.join(folder, "package.json"))),
      version,
    };
  }),
);

/** The same text is written once, with everything it belongs to. @type {Map<string, string[]>} */
const owners = new Map();
/** @param {string} owner @param {string} text */
function addText(owner, text) {
  owners.set(text, [...(owners.get(text) ?? []), owner]);
}
/** @type {string[]} */
const withoutText = [];
for (const [folder, about] of websitePackages) {
  const text = licenseText(folder);
  const owner = `${about.name}@${about.version}`;
  if (text) addText(owner, text);
  else
    withoutText.push(`${owner} (${packageEntry(about.name, about).licenses})`);
}
for (const folder of new Set(podFolders.values())) {
  const text = licenseText(folder);
  if (text) addText(readJson(path.join(folder, "package.json")).name, text);
}
for (const [owner, file] of TEXTS) {
  addText(owner, fs.readFileSync(file, "utf8").trim());
}

const line = "=".repeat(80);
const licenseTexts = [
  "The licenses of the software Curolia is built with.\nThe list by name is on https://curolia.com/licenses.",
  ...[...owners]
    .map(
      ([text, names]) => `${[...new Set(names)].sort().join("\n")}\n\n${text}`,
    )
    .sort(),
  `These packages come without a license text of their own. They name the license in brackets.\n\n${withoutText.sort().join("\n")}`,
].join(`\n\n${line}\n\n`);

const generated = { website, android, ios, server };
const outDir = path.join(webRoot, "src/generated");
fs.mkdirSync(outDir, { recursive: true });
fs.writeFileSync(
  path.join(outDir, "licenses.gen.ts"),
  `// Generated by apps/web/scripts/generate-licenses.mjs. Do not edit.
import type { LicenseEntry } from "@curolia/ui/about-dialog";

/** What each part of Curolia is built with. */
export const LICENSES: Record<
  "website" | "android" | "ios" | "server",
  LicenseEntry[]
> = ${JSON.stringify(generated, null, 2)};
`,
);
fs.writeFileSync(
  path.join(webRoot, "public/licenses.txt"),
  `${licenseTexts}\n`,
);

for (const [part, entries] of Object.entries(generated)) {
  console.log(`Licenses, ${part}: ${entries.length}`);
}
console.log(
  `License texts: ${owners.size}, and ${withoutText.length} packages without one`,
);
