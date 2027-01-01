import { passkeyErrorMessage } from "@/lib/passkeys";
import { supabase } from "@/lib/supabase";
import { Button } from "@curolia/ui/button";
import {
  Field,
  FieldDescription,
  FieldLabel,
  FormActions,
  FormSection,
} from "@curolia/ui/form-layout";
import {
  BorderedList,
  ListEmptyItem,
  MemberActions,
  MemberListRow,
  MemberPrimary,
} from "@curolia/ui/list";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { toast } from "sonner";

const dateFormat = new Intl.DateTimeFormat(undefined, { dateStyle: "medium" });

/** The person's passkeys, with buttons to add one for this device and to remove them. */
export function PasskeysSection({ userId }: { userId: string }) {
  const qc = useQueryClient();
  const queryKey = ["passkeys", userId];
  const [busy, setBusy] = useState(false);
  const passkeysQuery = useQuery({
    queryKey,
    queryFn: async () => {
      const { data, error } = await supabase.auth.passkey.list();
      if (error) throw error;
      return data;
    },
  });
  const passkeys = passkeysQuery.data ?? [];

  async function onAdd() {
    setBusy(true);
    const { error } = await supabase.auth.registerPasskey();
    setBusy(false);
    if (error) {
      const message = passkeyErrorMessage(error, "add");
      if (message) toast.error(message);
      return;
    }
    toast.success("Passkey added");
    await qc.invalidateQueries({ queryKey });
  }

  async function onRemove(passkeyId: string, name: string) {
    if (
      !window.confirm(`Remove "${name}"? You can no longer sign in with it.`)
    ) {
      return;
    }
    setBusy(true);
    const { error } = await supabase.auth.passkey.delete({ passkeyId });
    setBusy(false);
    if (error) {
      toast.error("We couldn't remove the passkey. Please try again.");
      return;
    }
    toast.success("Passkey removed");
    await qc.invalidateQueries({ queryKey });
  }

  return (
    <FormSection>
      <Field>
        <FieldLabel>Passkeys</FieldLabel>
        <FieldDescription>
          Sign in with your fingerprint, face or screen lock instead of your
          password. Your password keeps working.
        </FieldDescription>
      </Field>
      <BorderedList>
        {passkeysQuery.isLoading ? (
          <ListEmptyItem>Loading…</ListEmptyItem>
        ) : passkeysQuery.isError ? (
          <ListEmptyItem>We couldn't load your passkeys.</ListEmptyItem>
        ) : passkeys.length === 0 ? (
          <ListEmptyItem>No passkeys yet.</ListEmptyItem>
        ) : (
          passkeys.map((passkey) => {
            const name = passkey.friendly_name || "Passkey";
            return (
              <MemberListRow key={passkey.id}>
                <MemberPrimary
                  secondary={`added ${dateFormat.format(new Date(passkey.created_at))} · ${
                    passkey.last_used_at
                      ? `last used ${dateFormat.format(new Date(passkey.last_used_at))}`
                      : "never used"
                  }`}
                >
                  {name}
                </MemberPrimary>
                <MemberActions>
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    disabled={busy}
                    onClick={() => void onRemove(passkey.id, name)}
                  >
                    Remove
                  </Button>
                </MemberActions>
              </MemberListRow>
            );
          })
        )}
      </BorderedList>
      <FormActions>
        <Button type="button" disabled={busy} onClick={() => void onAdd()}>
          Add a passkey
        </Button>
      </FormActions>
    </FormSection>
  );
}
