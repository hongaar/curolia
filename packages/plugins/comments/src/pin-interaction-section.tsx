import type { PinInteractionSectionProps } from "@curolia/plugin-contract";
import { Button } from "@curolia/ui/button";
import { Input } from "@curolia/ui/input";
import {
  PluginPinCard,
  PluginPinContent,
  PluginPinError,
  PluginPinFormStack,
  PluginPinHeader,
  PluginPinItemByline,
  PluginPinItemList,
  PluginPinItemMain,
  PluginPinItemRow,
  PluginPinMuted,
  PluginPinSectionStack,
  PluginPinTitleRow,
} from "@curolia/ui/plugin-pin";
import { Textarea } from "@curolia/ui/textarea";
import { useQuery } from "@tanstack/react-query";
import { FlagIcon, Trash2Icon } from "lucide-react";
import { useMemo, useState } from "react";
import { toast } from "sonner";
import { CommentAuthorAvatar } from "./comment-author-avatar";
import { commentAuthorProfileHref } from "./comment-author-profile-href";
import {
  getStoredCommentDisplayName,
  setStoredCommentDisplayName,
} from "./display-name-storage";
import { formatCommentDate } from "./format-comment-date";
import { getOrCreateGuestId } from "./guest-id";
import { CommentsIcon } from "./icon";
import { commentsPluginMeta } from "./plugin-meta";
import { useCommentPolicy } from "./use-comment-policy";
import { useMapMemberAccess } from "./use-map-member-access";
import {
  useAddPinComment,
  useDeletePinComment,
  usePinComments,
} from "./use-pin-comments";
import { useRelativeTimeTick } from "./use-relative-time-tick";

export function CommentsPinInteractionSection({
  supabase,
  userId,
  pinId,
  mapId,
  onReportComment,
}: PinInteractionSectionProps) {
  const [body, setBody] = useState("");
  const [displayName, setDisplayName] = useState(() =>
    userId ? "" : getStoredCommentDisplayName(),
  );
  const commentsQuery = usePinComments(supabase, pinId);
  const addComment = useAddPinComment(supabase, pinId);
  const deleteComment = useDeletePinComment(supabase, pinId);
  const guestId = useMemo(
    () => (userId ? null : getOrCreateGuestId()),
    [userId],
  );

  const memberAccessQuery = useMapMemberAccess(supabase, mapId, userId);

  const profileQuery = useQuery({
    queryKey: ["profiles", userId, "display_name"],
    queryFn: async () => {
      const { data, error } = await supabase
        .from("profiles")
        .select("display_name")
        .eq("id", userId!)
        .maybeSingle();
      if (error) throw error;
      return data?.display_name?.trim() ?? "Traveler";
    },
    enabled: Boolean(userId),
  });

  const { canComment, requiresName, isLoading } = useCommentPolicy({
    supabase,
    mapId,
    userId,
    isMapMember: memberAccessQuery.data?.isMember === true,
  });

  const canModerateComments =
    memberAccessQuery.data?.canModerateComments === true;

  const comments = commentsQuery.data ?? [];
  const policyLoading = isLoading || memberAccessQuery.isLoading;

  useRelativeTimeTick(comments.length > 0, 30_000);

  if (policyLoading || commentsQuery.isLoading) {
    return (
      <PluginPinCard>
        <PluginPinHeader>
          <PluginPinTitleRow
            icon={<CommentsIcon />}
            title={commentsPluginMeta.displayName}
          />
        </PluginPinHeader>
        <PluginPinContent>
          <PluginPinMuted>Loading comments…</PluginPinMuted>
        </PluginPinContent>
      </PluginPinCard>
    );
  }

  if (!canComment && comments.length === 0) {
    return null;
  }

  const resolvedName = userId
    ? (profileQuery.data ?? "Traveler")
    : displayName.trim();

  const submit = async () => {
    const trimmedBody = body.trim();
    if (!trimmedBody) {
      toast.error("Write a comment first");
      return;
    }
    if (requiresName && !resolvedName) {
      toast.error("Enter your name");
      return;
    }
    if (!userId) {
      setStoredCommentDisplayName(resolvedName);
    }
    try {
      await addComment.mutateAsync({
        pinId,
        mapId,
        body: trimmedBody,
        authorDisplayName: resolvedName,
        authorUserId: userId ?? null,
        authorGuestId: userId ? null : getOrCreateGuestId(),
      });
      setBody("");
    } catch (e) {
      toast.error(e instanceof Error ? e.message : "Could not post comment");
    }
  };

  return (
    <PluginPinCard>
      <PluginPinHeader>
        <PluginPinTitleRow
          icon={<CommentsIcon />}
          title={commentsPluginMeta.displayName}
        />
      </PluginPinHeader>
      <PluginPinContent>
        <PluginPinSectionStack>
          {comments.length > 0 ? (
            <PluginPinItemList>
              {comments.map((comment) => {
                const isAuthor =
                  (userId != null && comment.author_user_id === userId) ||
                  (!userId &&
                    comment.author_guest_id != null &&
                    guestId != null &&
                    comment.author_guest_id === guestId);
                const canRemove = isAuthor || canModerateComments;
                const removeLabel = isAuthor
                  ? "Delete your comment"
                  : "Remove comment";
                return (
                  <PluginPinItemRow key={comment.id}>
                    <PluginPinItemMain>
                      <PluginPinItemByline
                        avatar={<CommentAuthorAvatar comment={comment} />}
                        title={comment.author_display_name}
                        titleHref={commentAuthorProfileHref(comment)}
                        meta={
                          <time dateTime={comment.created_at}>
                            {formatCommentDate(comment.created_at)}
                          </time>
                        }
                      />
                      <p>{comment.body}</p>
                    </PluginPinItemMain>
                    {!isAuthor && onReportComment ? (
                      <Button
                        variant="ghost"
                        size="icon-sm"
                        aria-label="Report comment"
                        onClick={() =>
                          onReportComment({
                            id: comment.id,
                            authorUserId: comment.author_user_id,
                            authorName: comment.author_display_name,
                          })
                        }
                      >
                        <FlagIcon />
                      </Button>
                    ) : null}
                    {canRemove ? (
                      <Button
                        variant="ghost"
                        size="icon-sm"
                        aria-label={removeLabel}
                        disabled={deleteComment.isPending}
                        onClick={() =>
                          void deleteComment.mutateAsync({
                            commentId: comment.id,
                            guestId: isAuthor ? guestId : null,
                          })
                        }
                      >
                        <Trash2Icon />
                      </Button>
                    ) : null}
                  </PluginPinItemRow>
                );
              })}
            </PluginPinItemList>
          ) : null}
          {canComment ? (
            <PluginPinFormStack>
              {requiresName ? (
                <Input
                  id="comment-author-name"
                  value={displayName}
                  onChange={(e) => setDisplayName(e.target.value)}
                  placeholder="Your name"
                  autoComplete="name"
                />
              ) : null}
              <Textarea
                value={body}
                onChange={(e) => setBody(e.target.value)}
                placeholder="Write a comment…"
                rows={3}
              />
              <Button
                size="sm"
                disabled={addComment.isPending || !body.trim()}
                onClick={() => void submit()}
              >
                Post comment
              </Button>
              {addComment.isError ? (
                <PluginPinError>
                  {addComment.error instanceof Error
                    ? addComment.error.message
                    : "Could not post comment"}
                </PluginPinError>
              ) : null}
            </PluginPinFormStack>
          ) : null}
        </PluginPinSectionStack>
      </PluginPinContent>
    </PluginPinCard>
  );
}
