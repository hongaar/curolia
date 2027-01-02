import type { Database } from "@/lib/database.types";
import { supabase } from "@/lib/supabase";

type Enums = Database["public"]["Enums"];
type Functions = Database["public"]["Functions"];

export type ReportTargetType = Enums["report_target"];
export type ReportReason = Enums["report_reason"];
export type ReportAction = Enums["report_action"];
export type ContentReport =
  Functions["list_content_reports"]["Returns"][number];
export type BlockedProfile =
  Functions["list_blocked_profiles"]["Returns"][number];

/** Someone who can be blocked: a comment by a visitor without an account has none. */
export type BlockTarget = { id: string; name: string };

/** The maker of something, as someone to block: not a visitor and not oneself. */
export function reportablePerson(
  userId: string | null | undefined,
  name: string | null | undefined,
  viewerId: string | undefined,
): BlockTarget | null {
  if (!userId || userId === viewerId) return null;
  return { id: userId, name: name?.trim() || "this person" };
}

export type ReportTarget = {
  type: ReportTargetType;
  id: string;
  /** Who made it, so that the same dialog can block them. */
  person?: BlockTarget | null;
};

export const REPORT_REASONS: readonly { value: ReportReason; label: string }[] =
  [
    { value: "spam", label: "Spam or misleading" },
    { value: "harassment", label: "Harassment or threats" },
    { value: "hate", label: "Hate or discrimination" },
    { value: "sexual", label: "Sexual content" },
    { value: "child_safety", label: "Endangers a child" },
    { value: "violence", label: "Violence or self-harm" },
    { value: "illegal", label: "Illegal, or uses someone else's work" },
    { value: "privacy", label: "Shares private information" },
    { value: "other", label: "Something else" },
  ];

export const REPORT_DETAILS_MAX_LENGTH = 2000;

export const BLOCKED_PROFILES_QUERY_KEY = ["blocked_profiles"] as const;
export const CONTENT_REPORTS_QUERY_KEY = ["content_reports"] as const;

export function reportReasonLabel(reason: ReportReason): string {
  return REPORT_REASONS.find((r) => r.value === reason)?.label ?? reason;
}

export async function reportContent(
  target: Pick<ReportTarget, "type" | "id">,
  reason: ReportReason,
  details: string,
): Promise<void> {
  const { error } = await supabase.rpc("report_content", {
    p_target_type: target.type,
    p_target_id: target.id,
    p_reason: reason,
    p_details: details,
  });
  if (error) throw error;
}

export async function blockProfile(profileId: string): Promise<void> {
  const { error } = await supabase.rpc("block_profile", {
    p_profile_id: profileId,
  });
  if (error) throw error;
}

export async function unblockProfile(profileId: string): Promise<void> {
  const { error } = await supabase.rpc("unblock_profile", {
    p_profile_id: profileId,
  });
  if (error) throw error;
}

export async function fetchBlockedProfiles(): Promise<BlockedProfile[]> {
  const { data, error } = await supabase.rpc("list_blocked_profiles");
  if (error) throw error;
  return data ?? [];
}

/** Open reports, or the ones an admin has closed. */
export async function fetchContentReports(
  closed: boolean,
): Promise<ContentReport[]> {
  const { data, error } = await supabase.rpc("list_content_reports", {
    p_status: closed ? "resolved" : "open",
  });
  if (error) throw error;
  return data ?? [];
}

export async function resolveContentReport(
  reportId: string,
  action: ReportAction,
): Promise<void> {
  const { error } = await supabase.rpc("resolve_content_report", {
    p_report_id: reportId,
    p_action: action,
  });
  if (error) throw error;
}

export async function restoreMap(mapId: string): Promise<void> {
  const { error } = await supabase.rpc("restore_map", { p_map_id: mapId });
  if (error) throw error;
}

export async function unsuspendAccount(userId: string): Promise<void> {
  const { error } = await supabase.rpc("unsuspend_account", {
    p_user_id: userId,
  });
  if (error) throw error;
}

/** What the database or an unexpected error says, for a toast. */
export function moderationErrorMessage(
  error: unknown,
  fallback: string,
): string {
  const message = (error as { message?: unknown } | null)?.message;
  return typeof message === "string" && message ? message : fallback;
}
