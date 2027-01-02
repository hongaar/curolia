#!/usr/bin/env node
// Writes the emoji the Android app's picker offers, with the words its search looks through,
// from the same data the web's picker loads (emojibase). Run through
// `npm run generate:emoji -w @curolia/mobile`; a test fails when the committed file is out of date.
import fs from "node:fs";
import { createRequire } from "node:module";
import path from "node:path";
import { fileURLToPath } from "node:url";

const require = createRequire(import.meta.url);
const mobileRoot = path.resolve(
  path.dirname(fileURLToPath(import.meta.url)),
  "..",
);
export const outPath = path.join(
  mobileRoot,
  "android/app/src/main/assets/emoji.json",
);

/** Skin tones and hair, which are parts of other emoji and not chosen by themselves. */
const PARTS = "component";

function sentence(text) {
  return text.charAt(0).toUpperCase() + text.slice(1);
}

/** The file's text: the groups in the data's order, each emoji with its name and search words. */
export function render() {
  const emoji = require("emojibase-data/en/data.json");
  const { groups } = require("emojibase-data/en/messages.json");
  const out = [...groups]
    .sort((a, b) => a.order - b.order)
    .filter((group) => group.key !== PARTS)
    .map((group) => ({
      name: sentence(group.message),
      emoji: emoji
        .filter((entry) => entry.group === group.order)
        .sort((a, b) => a.order - b.order)
        .map((entry) => [
          entry.emoji,
          entry.label,
          (entry.tags ?? [])
            .filter((tag) => !entry.label.includes(tag))
            .join(" "),
        ]),
    }));
  return `${JSON.stringify({ groups: out })}\n`;
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  fs.mkdirSync(path.dirname(outPath), { recursive: true });
  fs.writeFileSync(outPath, render());
  console.log(`Wrote ${path.relative(process.cwd(), outPath)}`);
}
