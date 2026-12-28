import { parsePublicProfilePathname } from "@/lib/profile-route";
import {
  blocksPublicCrawlers,
  isLikelyCrawlerUserAgent,
} from "@/lib/public-map-crawler-block";
import { resolveProfileBySlug } from "@/lib/resolve-profile-slug";
import {
  crawlerBlockedPage,
  type CrawlerBlockSsrResult,
} from "@/ssr/crawler-block";
import { absoluteUrl } from "@/ssr/seo";
import { createServerSupabase } from "@/ssr/server-supabase";

/**
 * Refuse crawlers on unlisted and restricted profile pages. Other visitors get
 * the app shell, which is already `noindex`, so only crawlers cost a lookup.
 */
export async function spaPublicProfileGuard(
  pathname: string,
  origin: string,
  template: string,
  userAgent: string | null | undefined,
): Promise<{ blocked: CrawlerBlockSsrResult } | null> {
  if (!isLikelyCrawlerUserAgent(userAgent)) return null;
  const slug = parsePublicProfilePathname(pathname);
  if (!slug) return null;

  const profile = await resolveProfileBySlug(slug, createServerSupabase());
  if (!profile || !blocksPublicCrawlers(profile)) return null;

  return {
    blocked: crawlerBlockedPage(
      "profile",
      template,
      absoluteUrl(origin, pathname),
    ),
  };
}
