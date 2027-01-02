import { existsSync, readdirSync, readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";

import {
  audiencePaths,
  homePage,
  landingPageAt,
  mediaUrl,
  photoCreditsFor,
  siteContent,
  storyAt,
} from "./site-content";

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
    ...readdirSync(resolve(contentDir, "texts")).map((name) => `texts/${name}`),
    ...readdirSync(resolve(contentDir, "pages")).map((name) => `pages/${name}`),
    ...readdirSync(resolve(contentDir, "stories")).map(
      (name) => `stories/${name}`,
    ),
  ];

  it.each(files)("%s only names photos that exist", (file) => {
    const content: unknown = JSON.parse(
      readFileSync(resolve(contentDir, file), "utf8"),
    );
    for (const path of mediaPaths(content)) {
      expect(existsSync(resolve(contentDir, path.slice(1))), path).toBe(true);
    }
  });

  it("fills in the stories a page names", () => {
    const stories = homePage.sections.filter(
      (section) => section.kind === "story",
    );
    expect(stories).toHaveLength(3);
    expect(stories[0]).toMatchObject({
      id: "stories",
      title: expect.any(String),
    });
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

describe("photo credits", () => {
  const names = (content: unknown) =>
    photoCreditsFor(content).map((credit) => credit.name);

  it("names who made the Unsplash photos on a page", () => {
    expect(names(landingPageAt("/for/city-trips"))).toContain("Léonard Cotte");
    expect(names(storyAt("the-long-table"))).toEqual([
      "Chad Montano",
      "Casey Lee",
    ]);
  });

  it("names nobody where all photos are our own", () => {
    expect(names(landingPageAt("/for/camping"))).toEqual([]);
  });
});

describe("audience pages", () => {
  // A page nobody links to is found only through the sitemap.
  it("are all linked in the footer", () => {
    const linked = siteContent.footer.columns.flatMap((column) =>
      column.links.map((link) => link.to),
    );
    expect(audiencePaths.filter((path) => !linked.includes(path))).toEqual([]);
  });
});
