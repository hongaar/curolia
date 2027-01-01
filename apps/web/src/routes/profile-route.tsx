import { useNativeScreen } from "@/hooks/use-native-screen";
import { featureFlags } from "@/lib/feature-flags";
import { hasNativeScreens } from "@/lib/native-screen";
import { siteOrigin } from "@/lib/site-origin";
import { saveProfile } from "@/lib/save-profile";
import { ProfilePage } from "@/pages/profile-page";
import { useAuth } from "@/providers/auth-provider";
import { useQueryClient } from "@tanstack/react-query";

/**
 * The person's own profile: the Android app's own screen behind the flag `nativeProfile`, else
 * the web page. Saving is done here, where the rules for a profile URL are; the photo and the
 * visibility are changed by the screen itself, which then says so (`profileChanged`).
 */
export function ProfileRoute() {
  const native = featureFlags.nativeProfile && hasNativeScreens();
  const { user } = useAuth();
  const queryClient = useQueryClient();

  useNativeScreen("profile", {
    enabled: native,
    // The address people see in front of their profile URL, as on the web page.
    params: user ? { host: new URL(siteOrigin()).host } : null,
    onAsk: async (what, data) => {
      if (!user) throw new Error("Signed out");
      if (what === "saveProfile") {
        const { displayName, bio, slug, currentSlug } = data as {
          displayName: string;
          bio: string;
          slug: string;
          currentSlug: string | null;
        };
        const problem = await saveProfile({
          userId: user.id,
          currentSlug,
          displayName,
          bio,
          slug,
        });
        if (problem) throw new Error(problem.message);
      } else if (what !== "profileChanged") {
        throw new Error(`Cannot do "${what}"`);
      }
      await queryClient.invalidateQueries({ queryKey: ["profile", user.id] });
      await queryClient.invalidateQueries({ queryKey: ["public_profile"] });
    },
  });
  return native ? null : <ProfilePage />;
}
