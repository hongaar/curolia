import { useUnsavedEdits } from "@/components/unsaved-edits/use-unsaved-edits";
import { Dialog } from "@curolia/ui/dialog";
import type { ReactNode } from "react";

/**
 * A dialog with a form that warns before edits are lost. Every way to close it
 * without saving must go through `onOpenChange`, so make "Cancel" a
 * `DialogClose`.
 */
export function FormDialog({
  open,
  dirty,
  onOpenChange,
  children,
}: {
  open: boolean;
  /** Whether the form holds something that closing would lose. */
  dirty: boolean;
  onOpenChange: (open: boolean) => void;
  children: ReactNode;
}) {
  const { leave, prompt } = useUnsavedEdits(open && dirty);
  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (next) onOpenChange(true);
        else leave(() => onOpenChange(false));
      }}
    >
      {children}
      {prompt}
    </Dialog>
  );
}
