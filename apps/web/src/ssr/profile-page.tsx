import { UserAvatar } from "@/components/user-avatar";
import { publicMapLinkHref } from "@/lib/app-paths";
import type { Database } from "@/lib/database.types";
import { defaultMapIcon } from "@/lib/map-display-icon";
import { mapRouteFromParts } from "@/lib/map-route";
import { formatPageTitle } from "@/lib/page-title";
import { publicProfileHref } from "@/lib/profile-route";
import {
  blocksPublicCrawlers,
  isLikelyCrawlerUserAgent,
} from "@/lib/public-map-crawler-block";
import { resolveProfileBySlug } from "@/lib/resolve-profile-slug";
import { crawlerBlockedPage } from "@/ssr/crawler-block";
import { assembleHtml } from "@/ssr/render-document";
import { absoluteUrl, DEFAULT_OG_IMAGE, SITE_NAME } from "@/ssr/seo";
import type { CuroliaMap, Profile } from "@/types/database";
import {
  MapCard,
  MapCardEmptyState,
  MapCardMasonryGrid,
} from "@curolia/ui/map-card";
import { AppPageLayout, PagePanel } from "@curolia/ui/page";
import {
  ProfileOverviewAside,
  ProfileOverviewIdentity,
  ProfileOverviewLayout,
  ProfileOverviewMain,
} from "@curolia/ui/profile-overview";
import type { SupabaseClient } from "@supabase/supabase-js";
import { renderToString } from "react-dom/server";
import { StaticRouter } from "react-router-dom";

export type ProfilePageSsrProps = {
  profile: Pick<
    Profile,
    "slug" | "display_name" | "bio" | "avatar_url" | "gravatar_hash"
  >;
  maps: Pick<
    CuroliaMap,
    "id" | "name" | "slug" | "description" | "cover_url" | "icon_emoji"
  >[];
};

function profileDisplayName(profile: ProfilePageSsrProps["profile"]): string {
  return profile.display_name?.trim() || profile.slug;
}

/** Signed-out view of `PublicProfilePage`, without the parts that need the app. */
function ProfilePageSsrView({ profile, maps }: ProfilePageSsrProps) {
  const displayName = profileDisplayName(profile);
  return (
    <AppPageLayout width="full">
      <ProfileOverviewLayout>
        <ProfileOverviewAside>
          <PagePanel mobileCard>
            <ProfileOverviewIdentity
              avatar={
                <UserAvatar
                  storedAvatarUrl={profile.avatar_url}
                  email={null}
                  gravatarHash={profile.gravatar_hash}
                  gravatarFallback={Boolean(profile.gravatar_hash?.trim())}
                  gravatarSize={256}
                  size="lg"
                  label={displayName}
                />
              }
              name={displayName}
              bio={profile.bio?.trim() || undefined}
            />
          </PagePanel>
        </ProfileOverviewAside>
        <ProfileOverviewMain>
          {maps.length === 0 ? (
            <MapCardEmptyState>No maps to show yet.</MapCardEmptyState>
          ) : (
            <MapCardMasonryGrid>
              {maps.map((map) => (
                <MapCard
                  key={map.id}
                  to={publicMapLinkHref(
                    mapRouteFromParts(profile.slug, map.slug),
                  )}
                  title={map.name}
                  description={map.description?.trim() || undefined}
                  coverUrl={map.cover_url}
                  iconEmoji={map.icon_emoji ?? defaultMapIcon()}
                  layoutSeed={map.id}
                />
              ))}
            </MapCardMasonryGrid>
          )}
        </ProfileOverviewMain>
      </ProfileOverviewLayout>
    </AppPageLayout>
  );
}

export function renderProfilePageHtml(props: ProfilePageSsrProps): string {
  return renderToString(
    <StaticRouter location={publicProfileHref(props.profile.slug)}>
      <ProfilePageSsrView {...props} />
    </StaticRouter>,
  );
}

/**
 * Public profiles get an indexable page; crawlers are refused on unlisted and
 * restricted ones. Null means: serve the app shell, which is `noindex`.
 */
export async function renderProfileRoute(
  profileSlug: string,
  origin: string,
  template: string,
  userAgent: string | null | undefined,
  client: SupabaseClient<Database>,
): Promise<{
  status: number;
  html: string;
  headers?: Record<string, string>;
} | null> {
  const resolved = await resolveProfileBySlug(profileSlug, client);
  if (!resolved) return null;
  const canonicalPath = publicProfileHref(resolved.canonicalSlug);
  const canonicalUrl = absoluteUrl(origin, canonicalPath);

  if (blocksPublicCrawlers(resolved)) {
    return isLikelyCrawlerUserAgent(userAgent)
      ? crawlerBlockedPage("profile", template, canonicalUrl)
      : null;
  }
  if (resolved.visibility !== "public") return null;

  if (resolved.redirected) {
    return { status: 301, headers: { Location: canonicalPath }, html: "" };
  }

  const [profileResult, mapsResult] = await Promise.all([
    client
      .from("profiles")
      .select("slug, display_name, bio, avatar_url, gravatar_hash")
      .eq("id", resolved.profileId)
      .eq("visibility", "public")
      .maybeSingle(),
    client
      .from("maps")
      .select("id, name, slug, description, cover_url, icon_emoji")
      .eq("created_by_user_id", resolved.profileId)
      .eq("visibility", "public")
      .order("updated_at", { ascending: false }),
  ]);
  if (profileResult.error) throw profileResult.error;
  if (mapsResult.error) throw mapsResult.error;
  const profile = profileResult.data;
  if (!profile) return null;

  const displayName = profileDisplayName(profile);
  return {
    status: 200,
    html: assembleHtml(
      template,
      {
        title: formatPageTitle(displayName),
        description:
          profile.bio?.trim().slice(0, 300) ||
          `Explore the public travel maps of ${displayName} on ${SITE_NAME}.`,
        imageUrl: profile.avatar_url?.trim() || DEFAULT_OG_IMAGE,
        imageAlt: displayName,
        canonicalUrl,
      },
      renderProfilePageHtml({ profile, maps: mapsResult.data }),
    ),
  };
}
