import type { Tag } from "@/types/database";

/**
 * Whether closing a tag's form would lose something. A new tag starts with any
 * color, so its color alone does not count.
 */
export function isTagDraftDirty(
  tag: Tag | null,
  draft: { name: string; color: string; emoji: string },
): boolean {
  return (
    draft.name.trim() !== (tag?.name ?? "") ||
    draft.emoji.trim() !== (tag?.icon_emoji ?? "") ||
    (tag !== null && draft.color !== tag.color)
  );
}
