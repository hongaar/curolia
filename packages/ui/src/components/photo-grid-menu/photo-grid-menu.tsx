import { MoreHorizontal } from "lucide-react";
import type * as React from "react";

import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuTrigger,
} from "../dropdown-menu";
import { PhotoGridActionButton } from "../photo-grid";

/**
 * Overflow menu for one photo; children are `DropdownMenuItem`s.
 *
 * Separate from `photo-grid`, which plugins load on every page, so that the
 * landing and login pages do not download the menu code.
 */
export function PhotoGridMenu({
  children,
  disabled,
  ariaLabel = "Photo options",
}: {
  children: React.ReactNode;
  disabled?: boolean;
  ariaLabel?: string;
}) {
  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        disabled={disabled}
        aria-label={ariaLabel}
        title={ariaLabel}
        render={<PhotoGridActionButton icon={MoreHorizontal} />}
      />
      <DropdownMenuContent align="end">{children}</DropdownMenuContent>
    </DropdownMenu>
  );
}
