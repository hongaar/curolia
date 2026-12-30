import { existsSync, readdirSync, readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";

import { homePage, mediaUrl } from "./site-content";

const contentDir = resolve(process.cwd(), "content");

function mediaPaths(value: unknown, found: string[] = []): string[] {
  if (typeof value === "string") {
    if (value.startsWith("/media/")) found.push(value);
  } else if (value && typeof value === "object") {
    for (const item of Object.values(value)) mediaPaths(item, found);
  }
  return found;
}

describe("content files", () => {
  const files = [
    "site.json",
    ...readdirSync(resolve(contentDir, "pages")).map((name) => `pages/${name}`),
  ];

  it.each(files)("%s only names photos that exist", (file) => {
    const content: unknown = JSON.parse(
      readFileSync(resolve(contentDir, file), "utf8"),
    );
    for (const path of mediaPaths(content)) {
      expect(existsSync(resolve(contentDir, path.slice(1))), path).toBe(true);
    }
  });

  it("replaces photo paths with addresses the site serves", () => {
    expect(mediaUrl("/media/landing/hero-valley.jpg")).not.toBe(
      "/media/landing/hero-valley.jpg",
    );
    expect(homePage.hero.photo.src).not.toMatch(/^\/media\//);
    expect(mediaUrl("/media/missing.jpg")).toBe("/media/missing.jpg");
    expect(mediaUrl("https://example.com/a.jpg")).toBe(
      "https://example.com/a.jpg",
    );
  });
});
