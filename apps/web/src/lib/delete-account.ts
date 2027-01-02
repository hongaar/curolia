import { supabase } from "@/lib/supabase";
import { useQuery } from "@tanstack/react-query";

/** A map the person owns, which goes with the account. */
export type DoomedMap = {
  name: string;
  emoji: string | null;
  pins: number;
  photos: number;
  /** Other people who are a member of it, and lose it. */
  members: number;
};

/** What deleting the account does, in numbers (`account_deletion_summary` in the database). */
export type DeletionSummary = {
  maps: DoomedMap[];
  /** Maps of other people the person is a member of. */
  joined_maps: number;
  /** Pins the person added to those maps, which stay. */
  pins_elsewhere: number;
  /** Comments the person wrote on those maps, which go. */
  comments: number;
};

export function useDeletionSummary(userId: string | undefined) {
  return useQuery({
    queryKey: ["account-deletion-summary", userId],
    enabled: Boolean(userId),
    // Always read anew: the person decides on what it says.
    gcTime: 0,
    queryFn: async (): Promise<DeletionSummary> => {
      const { data, error } = await supabase.rpc("account_deletion_summary");
      if (error || !data) throw error ?? new Error("No summary");
      return data as DeletionSummary;
    },
  });
}

export function plural(count: number, one: string, many = `${one}s`): string {
  return `${count} ${count === 1 ? one : many}`;
}

/** One map in words: "12 pins, 30 photos, shared with 2 people". */
export function doomedMapLine(map: DoomedMap): string {
  const parts = [plural(map.pins, "pin"), plural(map.photos, "photo")];
  if (map.members > 0) {
    parts.push(`shared with ${plural(map.members, "person", "people")}`);
  }
  return parts.join(", ");
}

/** Whether the typed text is the account's email address, which confirms the deletion. */
export function confirmsDeletion(
  typed: string,
  email: string | undefined,
): boolean {
  return !!email && typed.trim().toLowerCase() === email.trim().toLowerCase();
}

/**
 * Deletes the signed-in person's account for good (the `delete-account` Edge Function). Returns
 * what to tell them when it did not work, or `null`. The caller signs out afterwards.
 */
export async function deleteAccount(email: string): Promise<string | null> {
  const { error } = await supabase.functions.invoke("delete-account", {
    body: { confirm: email },
  });
  if (!error) return null;
  console.error("delete-account failed", error);
  return "We couldn't delete your account. Nothing was deleted. Please try again.";
}
