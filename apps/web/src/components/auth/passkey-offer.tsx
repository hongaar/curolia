import { getOnboardingCompleted } from "@/lib/onboarding-storage";
import {
  declinePasskeyOffer,
  forgetPasswordSignIn,
  passkeyOfferDue,
} from "@/lib/passkey-offer";
import { passkeyErrorMessage } from "@/lib/passkeys";
import { supabase } from "@/lib/supabase";
import { Button } from "@curolia/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@curolia/ui/dialog";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { KeyRound } from "lucide-react";
import { useState } from "react";
import { toast } from "sonner";

/**
 * Asks a person who just signed in with their password to add a passkey, in a small window over
 * the map. It waits for the welcome tour of a new account, and says nothing to an account that
 * has a passkey already. See `passkey-offer.ts` for how often it asks.
 */
export function PasskeyOffer({ userId }: { userId: string }) {
  const qc = useQueryClient();
  const [due] = useState(() => passkeyOfferDue(userId));
  const [answered, setAnswered] = useState(false);
  const [busy, setBusy] = useState(false);

  // The welcome tour reads the same thing under the same key.
  const tourQuery = useQuery({
    queryKey: ["onboarding-completed", userId],
    queryFn: () => getOnboardingCompleted(userId),
    enabled: due,
  });
  const passkeysQuery = useQuery({
    queryKey: ["passkeys", userId],
    queryFn: async () => {
      const { data, error } = await supabase.auth.passkey.list();
      if (error) throw error;
      return data;
    },
    enabled: due && tourQuery.data === true,
  });
  const open =
    due &&
    !answered &&
    passkeysQuery.isSuccess &&
    passkeysQuery.data.length === 0;

  function notNow() {
    declinePasskeyOffer(userId);
    forgetPasswordSignIn();
    setAnswered(true);
  }

  async function onAdd() {
    setBusy(true);
    const { error } = await supabase.auth.registerPasskey();
    setBusy(false);
    if (error) {
      // Closing the browser's own window leaves the question open.
      const message = passkeyErrorMessage(error, "add");
      if (message) toast.error(message);
      return;
    }
    forgetPasswordSignIn();
    setAnswered(true);
    toast.success("Passkey added");
    await qc.invalidateQueries({ queryKey: ["passkeys", userId] });
  }

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (!next && !busy) notNow();
      }}
    >
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Sign in faster next time</DialogTitle>
          <DialogDescription>
            Add a passkey and use your fingerprint, face or screen lock instead
            of your password.
          </DialogDescription>
        </DialogHeader>
        <DialogFooter>
          <Button variant="outline" disabled={busy} onClick={notNow}>
            Not now
          </Button>
          <Button disabled={busy} onClick={() => void onAdd()}>
            <KeyRound aria-hidden /> Add a passkey
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
