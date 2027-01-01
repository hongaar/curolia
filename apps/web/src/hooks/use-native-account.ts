import { getGravatarUrl } from "@/lib/gravatar";
import { supabase } from "@/lib/supabase";
import { useAuth } from "@/providers/auth-provider";
import type { Profile } from "@/types/database";
import { useQuery } from "@tanstack/react-query";

/**
 * The signed-in person's name and picture for the Android app's own account button:
 * the picture the web's account menu shows, so the stored photo or else Gravatar's.
 */
export function useNativeAccount(): {
  name: string | null;
  avatar: string | null;
} {
  const { user } = useAuth();
  const profileQuery = useQuery({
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
    enabled: Boolean(user),
  });
  const stored = profileQuery.data?.avatar_url?.trim() || null;
  const email = user?.email ?? null;
  // Only once the profile is read, so Gravatar's picture does not show first.
  const gravatarQuery = useQuery({
    queryKey: ["gravatar", email],
    queryFn: () => getGravatarUrl(email ?? "", 128),
    enabled: Boolean(email) && profileQuery.isFetched && !stored,
    staleTime: Infinity,
  });
  return {
    name: profileQuery.data?.display_name?.trim() || null,
    avatar: stored ?? gravatarQuery.data ?? null,
  };
}
