import { readFileSync } from "node:fs";
import { resolve } from "node:path";

import { expect, it } from "vitest";

const html = readFileSync(
  resolve(import.meta.dirname, "../../public/admin/index.html"),
  "utf8",
);

it.each(["/admin", "/admin/", "/admin/index.html"])(
  "the content editor finds its scripts when opened at %s",
  (path) => {
    const page = new DOMParser().parseFromString(html, "text/html");
    const scripts = [...page.querySelectorAll("script[src]")].map(
      (script) =>
        new URL(script.getAttribute("src")!, `https://curolia.test${path}`)
          .pathname,
    );
    expect(scripts).toEqual([
      "/admin/vendor/sveltia-cms.js",
      "/admin/story-tools.js",
    ]);
  },
);
