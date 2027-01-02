// Fails when the website and the sign-in settings do not name the same Android app, in which case
// passkeys stop working there. See "Passkeys" in README.md.
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import test from "node:test";
import { fileURLToPath } from "node:url";

const repoRoot = path.resolve(
  path.dirname(fileURLToPath(import.meta.url)),
  "../..",
);
const read = (file) => fs.readFileSync(path.join(repoRoot, file), "utf8");

const [{ target }] = JSON.parse(
  read("apps/web/public/.well-known/assetlinks.json"),
);
const origins = target.sha256_cert_fingerprints.map(
  (fingerprint) =>
    `android:apk-key-hash:${Buffer.from(fingerprint.replaceAll(":", ""), "hex").toString("base64url")}`,
);

for (const [workflow, site] of [
  ["staging.yml", "https://next.curolia.com"],
  ["deploy.yml", "https://curolia.com"],
]) {
  test(`${workflow} accepts passkeys from the website and the Android app`, () => {
    const [, value] = read(`.github/workflows/${workflow}`).match(
      /"webauthn_rp_origins": "([^"]*)"/,
    );
    assert.deepEqual(value.split(","), [site, ...origins]);
  });
}
