import { ImagesIcon } from "lucide-react";
import type * as React from "react";

import { cn } from "../../lib/utils";
import { CardHeader } from "../card";
import { SizedImage } from "../sized-image";
import styles from "./pin-detail-cover.module.css";

export type PinDetailCoverSurface = "sideSheet" | "bottomSheet" | "page";

const coverSurfaceClass: Record<PinDetailCoverSurface, string> = {
  sideSheet: styles.coverSideSheet,
  bottomSheet: styles.coverBottomSheet,
  page: styles.coverPage,
};

/**
 * The top of a pin's details: its cover photo edge to edge with the buttons
 * over it, or without a photo (`photo={false}`) the buttons as a row above the
 * title. Both keep the buttons at one place in the tree, so a dialog they own
 * stays open when the pin gets its first photo. Without `src` a photo's place
 * is held while its address is being signed.
 */
export function PinDetailCover({
  photo = true,
  src,
  alt,
  surface = "sideSheet",
  photoCount = 1,
  onOpen,
  actions,
}: {
  /** False for a pin without photos: only the buttons are shown. */
  photo?: boolean;
  src?: string | null;
  alt: string;
  surface?: PinDetailCoverSurface;
  /** Photos on the pin; more than one shows a count on the cover. */
  photoCount?: number;
  onOpen?: () => void;
  /** Buttons over the top right corner (close, open page, edit). */
  actions?: React.ReactNode;
}) {
  return (
    <div
      className={
        photo
          ? cn(styles.cover, coverSurfaceClass[surface])
          : cn(styles.top, surface !== "bottomSheet" && styles.topRaised)
      }
      data-bottom-sheet-bleed={
        photo && surface === "bottomSheet" ? "" : undefined
      }
    >
      {/* First, so a sheet that opens puts its focus on these, not the photo. */}
      <CardHeader className={photo ? styles.coverHost : undefined}>
        <div className={photo ? styles.coverActions : styles.topActions}>
          {actions}
        </div>
      </CardHeader>
      {photo && src ? (
        <button
          type="button"
          className={styles.coverOpen}
          aria-label={
            photoCount > 1 ? `Open photos (${photoCount})` : "Open photo"
          }
          onClick={onOpen}
        >
          <SizedImage
            className={styles.coverImage}
            src={src}
            size={surface === "page" ? "large" : "medium"}
            alt={alt}
          />
        </button>
      ) : null}
      {photo && !src ? (
        <div className={styles.coverPlaceholder} aria-hidden />
      ) : null}
      {photo && src && photoCount > 1 ? (
        <span className={styles.coverCount} aria-hidden>
          <ImagesIcon />
          {photoCount}
        </span>
      ) : null}
    </div>
  );
}

/** The pin's days as one quiet line above its text. */
export function PinDetailMeta({ children }: { children: React.ReactNode }) {
  return <p className={styles.meta}>{children}</p>;
}

/** Keeps the quiet line close to the text it introduces. */
export function PinDetailText({ children }: { children: React.ReactNode }) {
  return <div className={styles.textBlock}>{children}</div>;
}

/** Tags, days, place and weather of a pin as one wrapping row of badges. */
export function PinDetailBadgeRow({ children }: { children: React.ReactNode }) {
  return <div className={styles.badgeRow}>{children}</div>;
}

/** A neutral badge for a fact about the pin (days, place, weather). */
export function PinDetailBadge({
  icon,
  children,
  loading = false,
}: {
  icon?: React.ReactNode;
  children?: React.ReactNode;
  /** Holds the badge's place while its text loads. */
  loading?: boolean;
}) {
  return (
    <span
      className={cn(styles.badge, loading && styles.badgeLoading)}
      aria-hidden={loading || undefined}
    >
      {icon}
      <span className={styles.badgeText}>{children}</span>
    </span>
  );
}
