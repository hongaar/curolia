import { useOwnProfile } from "@/hooks/use-own-profile";
import { HomeChangelog } from "@/components/home/home-changelog";
import { UserAvatar } from "@/components/user-avatar";
import { profileEditHref, publicProfileHref } from "@/lib/profile-route";
import { useAuth } from "@/providers/auth-provider";
import { HomeFeedProfileLink } from "@curolia/ui/home-feed";

export function HomeSidebar() {
  const { user } = useAuth();

  const profileQuery = useOwnProfile();

  const profile = profileQuery.data;
  const profileHref = profile?.slug
    ? publicProfileHref(profile.slug)
    : profileEditHref();
  const username =
    profile?.display_name?.trim() ||
    (profile?.slug ? `@${profile.slug}` : user?.email) ||
    "you";

  return (
    <>
      <HomeFeedProfileLink
        to={profileHref}
        avatar={
          <UserAvatar
            storedAvatarUrl={profile?.avatar_url}
            email={user?.email}
            gravatarHash={profile?.gravatar_hash}
            gravatarFallback={!profileQuery.isLoading}
            gravatarSize={80}
            size="sm"
            label={username}
          />
        }
        title={`Signed in as ${username}`}
        subtitle="View my profile"
      />
      <HomeChangelog />
    </>
  );
}
