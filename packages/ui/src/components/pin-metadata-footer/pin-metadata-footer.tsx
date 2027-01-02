import type * as React from "react";

import styles from "./pin-metadata-footer.module.css";

export type PinMetadataFooterProps = {
  /** Primary created timestamp or source line. */
  createdLine: React.ReactNode;
  /** Optional last-modified line; hidden when omitted. */
  modifiedLine?: React.ReactNode;
  /** A `PinMetadataFooterAction` at the end of the strip, such as a way to report the pin. */
  action?: React.ReactNode;
};

export function PinMetadataFooter({
  createdLine,
  modifiedLine,
  action,
}: PinMetadataFooterProps) {
  return (
    <footer className={styles.footer}>
      {modifiedLine ? (
        <p className={styles.modified}>{modifiedLine}</p>
      ) : (
        <p>{createdLine}</p>
      )}
      {action}
    </footer>
  );
}

/** A button that reads as part of the footer's text. */
export function PinMetadataFooterAction({
  onClick,
  children,
}: {
  onClick?: () => void;
  children: React.ReactNode;
}) {
  return (
    <button type="button" className={styles.action} onClick={onClick}>
      {children}
    </button>
  );
}
