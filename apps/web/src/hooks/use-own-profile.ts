import { profileEditHref, publicProfileHref } from "@/lib/profile-route";
import { supabase } from "@/lib/supabase";
import { useAuth } from "@/providers/auth-provider";
import type { Profile } from "@/types/database";
import { useQuery } from "@tanstack/react-query";
import { useNavigate } from "react-router-dom";

/**
 * The signed-in person's whole profile. The only reader of the `profile` query:
 * one that selects fewer columns would leave every other user of it without
 * the rest, such as the slug in the account menu's link.
 */
export function useOwnProfile({ enabled = true }: { enabled?: boolean } = {}) {
  const { user } = useAuth();
  return useQuery({
    queryKey: ["profile", user?.id],
    queryFn: async () => {
      if (!user) return null;
      const { data, error } = await supabase
        .from("profiles")
        .select("*")
        .eq("id", user.id)
        .maybeSingle();
      if (error) throw error;
      return data as Profile | null;
    },
    enabled: Boolean(user) && enabled,
  });
}

/** Opens the person's own public page, for "Profile" in the web's and the Android app's account menu. */
export function useOpenOwnProfile() {
  const navigate = useNavigate();
  const profileQuery = useOwnProfile();
  return async () => {
    // A quick click can come before the profile is there.
    const profile = profileQuery.data ?? (await profileQuery.refetch()).data;
    void navigate(
      profile ? publicProfileHref(profile.slug) : profileEditHref(),
    );
  };
}
