import type { BlockTarget, ReportTarget } from "@/lib/moderation";
import { useModeration } from "@/providers/moderation-provider";
import { Button } from "@curolia/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@curolia/ui/dropdown-menu";
import { Ellipsis } from "lucide-react";

/** The "More" button beside someone else's profile or map: report it, or block the person. */
export function ModerationMenu({
  report,
  reportLabel,
  person,
  prominent = false,
}: {
  report: ReportTarget;
  reportLabel: string;
  person: BlockTarget;
  /** As tall as a normal button and with its border, to stand beside one. */
  prominent?: boolean;
}) {
  const { openReport, openBlock } = useModeration();
  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        render={
          <Button
            variant={prominent ? "outline" : "ghost"}
            size={prominent ? "icon" : "icon-sm"}
            aria-label="More options"
          />
        }
      >
        <Ellipsis />
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end">
        <DropdownMenuItem onClick={() => openReport(report)}>
          {reportLabel}
        </DropdownMenuItem>
        <DropdownMenuItem
          variant="destructive"
          onClick={() => openBlock(person)}
        >
          Block {person.name}
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
