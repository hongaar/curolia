/**
 * Reads the pages in `content/`. Edit them at `/admin`, or by hand: texts are
 * in `content/pages/*.json` and `content/site.json`, photos are files in
 * `content/media/` (keep photos under about 300 KB; 1400 px wide is plenty).
 */
import siteFile from "../../content/site.json";
import { campaigns } from "./campaigns";
import type {
  LandingPageContent,
  LandingPageFile,
  LandingSection,
  SiteContent,
  StoryContent,
} from "./landing-types";

const mediaFiles = import.meta.glob<string>(
  "../../content/media/**/*.{jpg,jpeg,png,webp,avif,svg}",
  { eager: true, query: "?url", import: "default" },
);

const MEDIA_PREFIX = "/media/";
const MEDIA_ROOT = "../../content/media/";

/** The address of a file in `content/media/`, which content names as `/media/…`. */
export function mediaUrl(path: string): string {
  if (!path.startsWith(MEDIA_PREFIX)) return path;
  return mediaFiles[MEDIA_ROOT + path.slice(MEDIA_PREFIX.length)] ?? path;
}

/** A copy of `content` with every `/media/…` path replaced by its address. */
export function withMediaUrls<T>(content: T): T {
  if (typeof content === "string") return mediaUrl(content) as T;
  if (Array.isArray(content)) return content.map(withMediaUrls) as T;
  if (content && typeof content === "object") {
    return Object.fromEntries(
      Object.entries(content).map(([key, value]) => [
        key,
        withMediaUrls(value),
      ]),
    ) as T;
  }
  return content;
}

export const siteContent = withMediaUrls(siteFile as SiteContent);

const storyFiles = import.meta.glob<StoryContent>(
  "../../content/stories/*.json",
  { eager: true, import: "default" },
);

/** The story in `content/stories/<name>.json`. */
export function storyNamed(name: string): StoryContent | undefined {
  return storyFiles[`../../content/stories/${name}.json`];
}

/** Fills in the stories a page names. A story that is gone is left out. */
export function withStories(page: LandingPageFile): LandingPageContent {
  return {
    ...page,
    sections: (page.sections ?? []).flatMap((section): LandingSection[] => {
      if (section.kind !== "story") return [section];
      const story = storyNamed(section.story);
      return story ? [{ ...story, kind: "story", id: section.id }] : [];
    }),
  };
}

const pageFiles = import.meta.glob<LandingPageFile>(
  "../../content/pages/*.json",
  { eager: true, import: "default" },
);

/** Every page in `content/pages/`. */
export const landingPages: LandingPageContent[] = Object.values(pageFiles).map(
  (page) => withMediaUrls(withStories(page)),
);

/** The page with this address, such as `/for/travel`. */
export function landingPageAt(path: string): LandingPageContent | undefined {
  return landingPages.find((page) => page.path === path);
}

/** Addresses of the pages for one kind of visitor, such as `/for/travel`. */
export const audiencePaths: string[] = [
  ...new Set(
    [...landingPages, ...campaigns]
      .map((page) => page.path)
      .filter((path) => path.startsWith("/for/")),
  ),
].sort();

export const homePage = landingPageAt("/") as LandingPageContent;
