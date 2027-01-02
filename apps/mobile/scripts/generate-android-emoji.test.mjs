import assert from "node:assert/strict";
import fs from "node:fs";
import test from "node:test";
import { outPath, render } from "./generate-android-emoji.mjs";

test("the Android emoji list matches the emoji data", () => {
  assert.equal(
    fs.readFileSync(outPath, "utf8"),
    render(),
    "Run `npm run generate:emoji -w @curolia/mobile`",
  );
});

test("the Android emoji list has the groups of the web's picker", () => {
  const { groups } = JSON.parse(render());
  assert.deepEqual(
    groups.map((group) => group.name),
    [
      "Smileys & emotion",
      "People & body",
      "Animals & nature",
      "Food & drink",
      "Travel & places",
      "Activities",
      "Objects",
      "Symbols",
      "Flags",
    ],
  );
  assert.ok(groups.every((group) => group.emoji.length > 0));
});
