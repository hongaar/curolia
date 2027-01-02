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
  size = "icon-sm",
}: {
  report: ReportTarget;
  reportLabel: string;
  person: BlockTarget;
  size?: "icon-sm" | "icon";
}) {
  const { openReport, openBlock } = useModeration();
  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        render={
          <Button variant="ghost" size={size} aria-label="More options" />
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
