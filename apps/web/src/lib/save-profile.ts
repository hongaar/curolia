import {
  profileSlugSaveErrorMessage,
  validateProfileSlugInput,
} from "@/lib/profile-slug";
import { supabase } from "@/lib/supabase";

/** Why a profile was not saved; `slug` when the profile URL is what has to change. */
export type SaveProfileProblem = { about: "slug" | "other"; message: string };

/**
 * Saves the name, bio and profile URL of the signed-in person's profile, and the photo's
 * address when given. Returns what went wrong, or null when it is saved.
 */
export async function saveProfile({
  userId,
  currentSlug,
  displayName,
  bio,
  slug,
  avatarUrl,
}: {
  userId: string;
  currentSlug: string | null | undefined;
  displayName: string;
  bio: string;
  slug: string;
  avatarUrl?: string;
}): Promise<SaveProfileProblem | null> {
  const slugProblem = await validateProfileSlugInput(userId, slug, currentSlug);
  if (slugProblem) return { about: "slug", message: slugProblem };

  const { error } = await supabase
    .from("profiles")
    .update({
      display_name: displayName.trim() || null,
      bio: bio.trim() || null,
      slug: slug.trim() || undefined,
      ...(avatarUrl === undefined
        ? {}
        : { avatar_url: avatarUrl.trim() || null }),
      updated_at: new Date().toISOString(),
    })
    .eq("id", userId);
  if (!error) return null;
  const message = profileSlugSaveErrorMessage(error);
  return {
    about: message.includes("profile URL") ? "slug" : "other",
    message,
  };
}
