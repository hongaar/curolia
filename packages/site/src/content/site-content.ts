/**
 * Reads the pages in `content/`. Edit them at `/admin`, or by hand: texts are
 * in `content/pages/*.json` and `content/site.json`, photos are files in
 * `content/media/` (keep photos under about 300 KB; 1400 px wide is plenty).
 */
import homeFile from "../../content/pages/home.json";
import siteFile from "../../content/site.json";
import type { LandingPageContent, SiteContent } from "./landing-types";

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

export const homePage = withMediaUrls(homeFile as LandingPageContent);
