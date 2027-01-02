import { UserAvatar } from "@/components/user-avatar";
import { useBlockProfile } from "@/hooks/use-block-profile";
import {
  BLOCKED_PROFILES_QUERY_KEY,
  fetchBlockedProfiles,
  moderationErrorMessage,
} from "@/lib/moderation";
import { Button } from "@curolia/ui/button";
import {
  Field,
  FieldDescription,
  FieldLabel,
  FormSection,
} from "@curolia/ui/form-layout";
import {
  BorderedList,
  ListEmptyItem,
  MemberActions,
  MemberAvatar,
  MemberListRow,
  MemberPrimary,
} from "@curolia/ui/list";
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { toast } from "sonner";

/** The people this person has blocked, each with a button to undo it. */
export function BlockedProfilesSection({ userId }: { userId: string }) {
  const { unblock } = useBlockProfile();
  const [busyId, setBusyId] = useState<string | null>(null);
  const blockedQuery = useQuery({
    queryKey: [...BLOCKED_PROFILES_QUERY_KEY, userId],
    queryFn: fetchBlockedProfiles,
  });
  const blocked = blockedQuery.data ?? [];

  async function onUnblock(id: string, name: string) {
    setBusyId(id);
    try {
      await unblock(id);
      toast.success(`${name} is no longer blocked`);
    } catch (error) {
      toast.error(
        moderationErrorMessage(error, `We couldn't unblock ${name}.`),
      );
    }
    setBusyId(null);
  }

  return (
    <FormSection>
      <Field>
        <FieldLabel>Blocked people</FieldLabel>
        <FieldDescription>
          You and the people you block don't see each other's profile, maps and
          comments. Block someone from the menu on their profile or map.
        </FieldDescription>
      </Field>
      <BorderedList>
        {blockedQuery.isLoading ? (
          <ListEmptyItem>Loading…</ListEmptyItem>
        ) : blockedQuery.isError ? (
          <ListEmptyItem>
            We couldn't load the people you blocked.
          </ListEmptyItem>
        ) : blocked.length === 0 ? (
          <ListEmptyItem>You haven't blocked anyone.</ListEmptyItem>
        ) : (
          blocked.map((person) => {
            const name = person.display_name?.trim() || person.slug;
            return (
              <MemberListRow key={person.id}>
                <MemberAvatar>
                  <UserAvatar
                    storedAvatarUrl={person.avatar_url}
                    email={null}
                    gravatarHash={person.gravatar_hash}
                    gravatarFallback={Boolean(person.gravatar_hash?.trim())}
                    size="sm"
                    label={name}
                  />
                </MemberAvatar>
                <MemberPrimary>{name}</MemberPrimary>
                <MemberActions>
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    aria-label={`Unblock ${name}`}
                    disabled={busyId !== null}
                    onClick={() => void onUnblock(person.id, name)}
                  >
                    Unblock
                  </Button>
                </MemberActions>
              </MemberListRow>
            );
          })
        )}
      </BorderedList>
    </FormSection>
  );
}
