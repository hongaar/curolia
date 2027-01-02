import { useBlockProfile } from "@/hooks/use-block-profile";
import { moderationErrorMessage, type BlockTarget } from "@/lib/moderation";
import { Button } from "@curolia/ui/button";
import {
  Dialog,
  DialogBody,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@curolia/ui/dialog";
import { useState } from "react";
import { toast } from "sonner";

export function BlockDialog({
  person,
  open,
  onOpenChange,
}: {
  person: BlockTarget;
  open: boolean;
  onOpenChange: (open: boolean) => void;
}) {
  const { block } = useBlockProfile();
  const [busy, setBusy] = useState(false);

  async function confirm() {
    setBusy(true);
    try {
      await block(person);
      onOpenChange(false);
      toast.success(`${person.name} is blocked`);
    } catch (error) {
      toast.error(
        moderationErrorMessage(error, `We couldn't block ${person.name}.`),
      );
    }
    setBusy(false);
  }

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (!busy) onOpenChange(next);
      }}
    >
      <DialogContent>
        <DialogHeader showCloseButton={!busy}>
          <DialogTitle>Block {person.name}?</DialogTitle>
        </DialogHeader>
        <DialogBody>
          <DialogDescription>
            While signed in, you won't see each other's profile, maps and
            comments, and you can't follow or invite each other. We don't tell
            them. Maps you are both a member of stay open to you both. You can
            unblock them in Settings.
          </DialogDescription>
        </DialogBody>
        <DialogFooter>
          <Button
            variant="outline"
            disabled={busy}
            onClick={() => onOpenChange(false)}
          >
            Cancel
          </Button>
          <Button
            variant="destructive"
            disabled={busy}
            onClick={() => void confirm()}
          >
            {busy ? "Blocking…" : "Block"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
