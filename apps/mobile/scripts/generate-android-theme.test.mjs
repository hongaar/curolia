import assert from "node:assert/strict";
import fs from "node:fs";
import test from "node:test";
import { outPath, render } from "./generate-android-theme.mjs";

test("the Android colors match the web tokens", () => {
  assert.equal(
    fs.readFileSync(outPath, "utf8"),
    render(),
    "Run `npm run generate:theme -w @curolia/mobile` and record the screenshots again",
  );
});
