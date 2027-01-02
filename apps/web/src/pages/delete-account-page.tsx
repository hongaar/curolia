import { PageBackButton } from "@/components/layout/page-back-button";
import {
  confirmsDeletion,
  deleteAccount,
  doomedMapLine,
  plural,
  useDeletionSummary,
  type DeletionSummary,
} from "@/lib/delete-account";
import { useAuth } from "@/providers/auth-provider";
import { Button } from "@curolia/ui/button";
import { CautionPanel } from "@curolia/ui/caution-panel";
import {
  Field,
  FieldControl,
  FieldDescription,
  FieldError,
  FieldLabel,
  FormActions,
  FormSection,
} from "@curolia/ui/form-layout";
import { Input } from "@curolia/ui/input";
import {
  BorderedList,
  ListEmptyItem,
  MemberListRow,
  MemberPrimary,
} from "@curolia/ui/list";
import {
  AppPageLayout,
  PageFormBlockSpaced,
  PageHeader,
  PageHeaderLead,
  PageHeaderTitle,
  PagePanel,
  PageSectionSubheading,
} from "@curolia/ui/page";
import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { toast } from "sonner";

/**
 * What goes and what stays, and the field that confirms it. The native Android screen
 * (`ui/deleteaccount`) says the same in the same words, so change them together.
 */
export function DeleteAccountForm({
  summary,
  email,
  onDelete,
}: {
  summary: DeletionSummary;
  email: string | undefined;
  /** Deletes the account; answers what went wrong, or `null`. */
  onDelete: () => Promise<string | null>;
}) {
  const [typed, setTyped] = useState("");
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState<string | null>(null);
  const shared = summary.maps.filter((map) => map.members > 0).length;
  const staying = summary.joined_maps > 0;

  async function submit() {
    if (!confirmsDeletion(typed, email) || busy) return;
    setBusy(true);
    setProblem(null);
    const result = await onDelete();
    if (result) {
      setBusy(false);
      setProblem(result);
    }
  }

  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        void submit();
      }}
    >
      <PageFormBlockSpaced>
        <FormSection>
          <PageSectionSubheading>What is deleted</PageSectionSubheading>
          <Field>
            <FieldLabel>
              Your {summary.maps.length === 1 ? "map" : "maps"}, with all pins
              and photos
            </FieldLabel>
            <FieldControl>
              <BorderedList>
                {summary.maps.length === 0 ? (
                  <ListEmptyItem>You have no maps of your own.</ListEmptyItem>
                ) : (
                  summary.maps.map((map, index) => (
                    <MemberListRow key={index}>
                      <MemberPrimary secondary={doomedMapLine(map)}>
                        {map.emoji ? `${map.emoji} ` : ""}
                        {map.name}
                      </MemberPrimary>
                    </MemberListRow>
                  ))
                )}
              </BorderedList>
            </FieldControl>
            <FieldDescription>
              Also deleted: your profile and profile photo, your comments and
              reactions, who you follow and who follows you, your notifications,
              API keys and the accounts you linked to plugins.
            </FieldDescription>
          </Field>
          {shared > 0 ? (
            <CautionPanel
              title={
                shared === 1
                  ? "A shared map is deleted for everyone"
                  : "Shared maps are deleted for everyone"
              }
              description={
                <>
                  {plural(shared, "map")} of yours {shared === 1 ? "is" : "are"}{" "}
                  shared with other people, who lose{" "}
                  {shared === 1 ? "it" : "them"} too. To keep a map for them,
                  first make one of them its owner under Sharing in the
                  map&apos;s settings.
                </>
              }
            />
          ) : null}
        </FormSection>

        {staying ? (
          <FormSection>
            <PageSectionSubheading>What stays</PageSectionSubheading>
            <Field>
              <FieldDescription>
                You are a member of {plural(summary.joined_maps, "map")} of
                other people. The {plural(summary.pins_elsewhere, "pin")} you
                added there, with their photos, stay on those maps without your
                name. Delete them first if you want them gone.
                {summary.comments > 0
                  ? ` Your ${plural(summary.comments, "comment")} there ${summary.comments === 1 ? "is" : "are"} deleted.`
                  : ""}
              </FieldDescription>
            </Field>
          </FormSection>
        ) : null}

        <FormSection>
          <PageSectionSubheading>Confirm</PageSectionSubheading>
          <Field>
            <FieldLabel htmlFor="delete-account-confirm">
              Type your email address to confirm
            </FieldLabel>
            <FieldDescription>
              Your account is deleted right away and cannot be brought back.
              Your address is {email}.
            </FieldDescription>
            <FieldControl>
              <Input
                id="delete-account-confirm"
                type="email"
                autoComplete="off"
                autoCapitalize="none"
                spellCheck={false}
                value={typed}
                disabled={busy}
                onChange={(event) => setTyped(event.target.value)}
              />
            </FieldControl>
          </Field>
          {problem ? <FieldError>{problem}</FieldError> : null}
          <FormActions>
            <Button
              type="submit"
              variant="destructive"
              disabled={busy || !confirmsDeletion(typed, email)}
            >
              {busy ? "Deleting…" : "Delete my account for good"}
            </Button>
            <Button
              variant="outline"
              disabled={busy}
              render={<Link to="/settings" />}
            >
              Keep my account
            </Button>
          </FormActions>
        </FormSection>
      </PageFormBlockSpaced>
    </form>
  );
}

export function DeleteAccountPage() {
  const { user, signOut } = useAuth();
  const navigate = useNavigate();
  const summary = useDeletionSummary(user?.id);

  async function onDelete() {
    if (!user?.email) return "You are signed out.";
    const problem = await deleteAccount(user.email);
    if (problem) return problem;
    // The session no longer exists; this forgets it in the browser.
    await signOut().catch(() => {});
    toast.success("Your account is deleted.");
    navigate("/", { replace: true });
    return null;
  }

  return (
    <AppPageLayout toolbar={<PageBackButton />}>
      <PagePanel>
        <PageHeader>
          <PageHeaderTitle>Delete account</PageHeaderTitle>
          <PageHeaderLead>
            This deletes your Curolia account and everything in it, for good.
          </PageHeaderLead>
        </PageHeader>
        {summary.data ? (
          <DeleteAccountForm
            summary={summary.data}
            email={user?.email}
            onDelete={onDelete}
          />
        ) : (
          <PageFormBlockSpaced>
            <Field>
              <FieldDescription>
                {summary.isError
                  ? "Could not load what your account holds. Check your connection and try again."
                  : "Loading…"}
              </FieldDescription>
            </Field>
          </PageFormBlockSpaced>
        )}
      </PagePanel>
    </AppPageLayout>
  );
}
