import type * as React from "react";

import { buttonClassName } from "../button";
import {
  DropdownMenuContent,
  DropdownMenuLabel,
  DropdownMenuTrigger,
} from "../dropdown-menu";
import styles from "./floating-nav-bar.module.css";

/** How many notifications are unread. Say the number in the button's or row's name too. */
function UnreadBadge({ count, corner }: { count: number; corner?: boolean }) {
  return (
    <span
      className={styles.unreadBadge}
      data-corner={corner || undefined}
      aria-hidden
    >
      {count > 9 ? "9+" : count}
    </span>
  );
}

export function AccountMenuTrigger({
  children,
  unreadCount = 0,
  ...props
}: React.ComponentProps<typeof DropdownMenuTrigger> & {
  /** Shown on the corner of the button. */
  unreadCount?: number;
}) {
  return (
    <DropdownMenuTrigger
      className={buttonClassName({
        variant: "outline",
        className: styles.accountTrigger,
      })}
      {...props}
    >
      {children}
      {unreadCount > 0 ? <UnreadBadge count={unreadCount} corner /> : null}
    </DropdownMenuTrigger>
  );
}

export function AccountMenuContent({
  children,
  ...props
}: React.ComponentProps<typeof DropdownMenuContent>) {
  return (
    <DropdownMenuContent align="end" className={styles.menuWidth} {...props}>
      {children}
    </DropdownMenuContent>
  );
}

export function AccountMenuSignedInLabel({
  displayName,
  email,
}: {
  displayName?: string | null;
  email?: string | null;
}) {
  const label = displayName?.trim() || email || "—";

  return (
    <DropdownMenuLabel className={styles.menuSignedIn}>
      <span className={styles.menuSignedIn}>Signed in</span>
      <span className={styles.menuEmail}>{label}</span>
    </DropdownMenuLabel>
  );
}

export function AccountMenuItemIcon({
  children,
}: {
  children: React.ReactNode;
}) {
  return <span className={styles.menuIcon}>{children}</span>;
}

export function AccountMenuItemLabel({
  children,
  showUnreadDot = false,
  unreadCount = 0,
}: {
  children: React.ReactNode;
  showUnreadDot?: boolean;
  /** The number at the end of the row, instead of the dot. */
  unreadCount?: number;
}) {
  return (
    <span className={styles.menuItemLabel}>
      {children}
      {showUnreadDot ? (
        <span className={styles.menuItemUnreadDot} aria-hidden />
      ) : null}
      {unreadCount > 0 ? <UnreadBadge count={unreadCount} /> : null}
    </span>
  );
}

export const floatingNavStyles = styles;
