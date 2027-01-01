import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import test from "node:test";
import { outPath, render } from "./generate-android-theme.mjs";

test("the Android colors match the web tokens", () => {
  assert.equal(
    fs.readFileSync(outPath, "utf8"),
    render(),
    "Run `npm run generate:theme -w @curolia/mobile` and record the screenshots again",
  );
});

test("the opening screen has the theme's background", () => {
  const [light, dark] = [
    ...render().matchAll(/^ {4}background = Color\(0xFF(\w+)\)/gm),
  ].map((match) => match[1]);
  const res = new URL("../android/app/src/main/res/", import.meta.url);
  for (const [dir, color] of [
    ["values", light],
    ["values-night", dark],
  ]) {
    const xml = fs.readFileSync(new URL(`${dir}/opening.xml`, res), "utf8");
    assert.match(xml, new RegExp(`#${color}<`), path.join(dir, "opening.xml"));
  }
});
