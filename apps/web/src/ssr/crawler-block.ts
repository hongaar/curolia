import type { MapWithOwnerSlug } from "@/lib/fetch-public-map";
import {
  BLOCK_PUBLIC_CRAWLERS_ROBOTS,
  crawlerBlockResponseHeaders,
  isLikelyCrawlerUserAgent,
  blocksPublicCrawlers,
} from "@/lib/public-map-crawler-block";
import { assembleHtml, type PageMeta } from "@/ssr/render-document";
import { SITE_NAME } from "@/ssr/seo";

export type CrawlerBlockSsrResult = {
  status: number;
  html: string;
  headers?: Record<string, string>;
};

export function publicMapCrawlerBlockMeta(
  map: MapWithOwnerSlug,
): Pick<PageMeta, "robots"> | null {
  if (!blocksPublicCrawlers(map)) return null;
  return { robots: BLOCK_PUBLIC_CRAWLERS_ROBOTS };
}

export function publicMapCrawlerBlockHeaders(
  map: MapWithOwnerSlug,
): Record<string, string> | null {
  if (!blocksPublicCrawlers(map)) return null;
  return crawlerBlockResponseHeaders();
}

export function maybeBlockCrawlerRequest(
  map: MapWithOwnerSlug,
  userAgent: string | null | undefined,
  template: string,
  canonicalUrl: string,
): CrawlerBlockSsrResult | null {
  if (!blocksPublicCrawlers(map)) return null;
  if (!isLikelyCrawlerUserAgent(userAgent)) return null;
  return crawlerBlockedPage("map", template, canonicalUrl);
}

export function crawlerBlockedPage(
  subject: "map" | "profile",
  template: string,
  canonicalUrl: string,
): CrawlerBlockSsrResult {
  const heading = `${subject === "map" ? "Map" : "Profile"} not available to crawlers`;
  return {
    status: 403,
    headers: crawlerBlockResponseHeaders(),
    html: assembleHtml(
      template,
      {
        title: `${heading} — ${SITE_NAME}`,
        description: `The owner asked ${SITE_NAME} not to serve this ${subject} to automated crawlers.`,
        robots: BLOCK_PUBLIC_CRAWLERS_ROBOTS,
        canonicalUrl,
      },
      `<main><h1>${heading}</h1><p>This ${subject} is not available to automated crawlers.</p></main>`,
    ),
  };
}
