import { FormDialog } from "@/components/unsaved-edits/form-dialog";
import { useBlockProfile } from "@/hooks/use-block-profile";
import {
  moderationErrorMessage,
  REPORT_DETAILS_MAX_LENGTH,
  REPORT_REASONS,
  reportContent,
  type ReportReason,
  type ReportTarget,
  type ReportTargetType,
} from "@/lib/moderation";
import { Button } from "@curolia/ui/button";
import {
  DialogBody,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogFormStack,
  DialogHeader,
  DialogTitle,
} from "@curolia/ui/dialog";
import { Field, FieldControl, FieldLabel } from "@curolia/ui/form-layout";
import { Label } from "@curolia/ui/label";
import { SelectList, SelectListOption } from "@curolia/ui/list";
import { PageSwitchRow } from "@curolia/ui/page";
import { Switch } from "@curolia/ui/switch";
import { Textarea } from "@curolia/ui/textarea";
import { useId, useState } from "react";
import { toast } from "sonner";

const TITLES: Record<ReportTargetType, string> = {
  profile: "Report profile",
  map: "Report map",
  pin: "Report pin",
  comment: "Report comment",
};

export function ReportDialog({
  target,
  open,
  onOpenChange,
}: {
  target: ReportTarget;
  open: boolean;
  onOpenChange: (open: boolean) => void;
}) {
  const id = useId();
  const { block } = useBlockProfile();
  const [reason, setReason] = useState<ReportReason | null>(null);
  const [details, setDetails] = useState("");
  const [alsoBlock, setAlsoBlock] = useState(false);
  const [sending, setSending] = useState(false);
  const person = target.person ?? null;

  function close() {
    onOpenChange(false);
    setReason(null);
    setDetails("");
    setAlsoBlock(false);
  }

  async function send() {
    if (!reason) return;
    setSending(true);
    try {
      await reportContent(target, reason, details);
    } catch (error) {
      toast.error(
        moderationErrorMessage(error, "We couldn't send your report."),
      );
      setSending(false);
      return;
    }
    close();
    toast.success("Thanks, we'll look at your report");
    if (alsoBlock && person) {
      try {
        await block(person);
        toast.success(`${person.name} is blocked`);
      } catch (error) {
        toast.error(
          moderationErrorMessage(error, `We couldn't block ${person.name}.`),
        );
      }
    }
    setSending(false);
  }

  return (
    <FormDialog
      open={open}
      dirty={Boolean(details.trim())}
      onOpenChange={(next) => {
        if (!next && !sending) close();
      }}
    >
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{TITLES[target.type]}</DialogTitle>
        </DialogHeader>
        <DialogBody>
          <DialogFormStack>
            <DialogDescription>
              We don't tell {person ? person.name : "the person who made this"}{" "}
              who reported it.
            </DialogDescription>
            <Field>
              <FieldLabel id={`${id}-reason`}>What is wrong?</FieldLabel>
              <SelectList
                name={`${id}-reason`}
                aria-labelledby={`${id}-reason`}
                value={reason ?? ""}
                onValueChange={(next) => setReason(next as ReportReason)}
                disabled={sending}
              >
                {REPORT_REASONS.map(({ value, label }) => (
                  <SelectListOption key={value} value={value} label={label} />
                ))}
              </SelectList>
            </Field>
            <Field>
              <FieldLabel htmlFor={`${id}-details`}>
                Anything we should know? (optional)
              </FieldLabel>
              <FieldControl>
                <Textarea
                  id={`${id}-details`}
                  value={details}
                  rows={3}
                  maxLength={REPORT_DETAILS_MAX_LENGTH}
                  disabled={sending}
                  onChange={(e) => setDetails(e.target.value)}
                />
              </FieldControl>
            </Field>
            {person ? (
              <PageSwitchRow
                label={
                  <Label htmlFor={`${id}-block`}>
                    Also block {person.name}
                  </Label>
                }
                hint="You won't see each other's profile, maps and comments."
                control={
                  <Switch
                    id={`${id}-block`}
                    checked={alsoBlock}
                    disabled={sending}
                    onCheckedChange={(checked) =>
                      setAlsoBlock(checked === true)
                    }
                  />
                }
              />
            ) : null}
          </DialogFormStack>
        </DialogBody>
        <DialogFooter>
          <DialogClose render={<Button variant="outline" disabled={sending} />}>
            Cancel
          </DialogClose>
          <Button disabled={!reason || sending} onClick={() => void send()}>
            {sending ? "Sending…" : "Send report"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </FormDialog>
  );
}
