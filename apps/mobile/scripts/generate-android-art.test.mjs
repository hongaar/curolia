import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import test from "node:test";
import { outDir, pictures, render } from "./generate-android-art.mjs";

test("the Android map and logo match the web's artwork", () => {
  for (const [name, text] of Object.entries(render())) {
    assert.equal(
      fs.readFileSync(path.join(outDir, name), "utf8"),
      text,
      "Run `npm run generate:art -w @curolia/mobile` and record the screenshots again",
    );
  }
});

test("the Android pictures of the map styles are the web's", () => {
  for (const [name, picture] of Object.entries(pictures())) {
    assert.ok(
      fs.readFileSync(path.join(outDir, name)).equals(picture),
      `${name}: run \`npm run generate:art -w @curolia/mobile\` and record the screenshots again`,
    );
  }
});
