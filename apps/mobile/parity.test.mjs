// Fails when a web page or plugin is missing from parity.json, so every feature
// has a stated answer for Android. See "Android app" in AGENTS.md.
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import test from "node:test";
import { fileURLToPath } from "node:url";

const mobileRoot = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(mobileRoot, "../..");
const parity = JSON.parse(
  fs.readFileSync(path.join(mobileRoot, "parity.json"), "utf8"),
);

function webPages() {
  return fs
    .readdirSync(path.join(repoRoot, "apps/web/src/pages"))
    .filter((file) => file.endsWith(".tsx") && !file.includes(".test."))
    .map((file) => file.replace(/\.tsx$/, ""));
}

/** The same list the web app's plugin registry is generated from. */
function webPlugins() {
  const { dependencies } = JSON.parse(
    fs.readFileSync(path.join(repoRoot, "apps/web/package.json"), "utf8"),
  );
  return Object.keys(dependencies)
    .filter(
      (name) =>
        name.startsWith("@curolia/plugin-") &&
        name !== "@curolia/plugin-contract",
    )
    .map((name) => name.replace("@curolia/plugin-", ""));
}

function checkList(kind, actual) {
  const listed = Object.keys(parity[kind]);
  const missing = actual.filter((name) => !listed.includes(name));
  const gone = listed.filter((name) => !actual.includes(name));
  assert.deepEqual(
    missing,
    [],
    `Add these ${kind} to apps/mobile/parity.json and say how Android shows them`,
  );
  assert.deepEqual(
    gone,
    [],
    `Remove these ${kind} from apps/mobile/parity.json; the web app no longer has them`,
  );
}

test("every web page is listed", () => checkList("pages", webPages()));

test("every plugin is listed", () => checkList("plugins", webPlugins()));

const answers = ["native", "partial", "browser", "missing"];

test("every entry says how Android shows it", () => {
  for (const kind of ["pages", "plugins"]) {
    for (const [name, entry] of Object.entries(parity[kind])) {
      assert.ok(
        answers.includes(entry.android),
        `${kind}.${name}: android must be one of ${answers.join(", ")}`,
      );
      // `browser` opens in the phone's browser; `missing` is not in the app yet.
      if (entry.android === "browser" || entry.android === "missing") continue;
      assert.ok(
        entry.test,
        `${kind}.${name}: a ${entry.android} entry names its Android test in "test"`,
      );
      assert.ok(
        fs.existsSync(path.join(repoRoot, entry.test)),
        `${kind}.${name}: ${entry.test} does not exist`,
      );
      assert.equal(
        Boolean(entry.missing),
        entry.android === "partial",
        `${kind}.${name}: only a partial entry says in "missing" what the app lacks`,
      );
    }
  }
});
