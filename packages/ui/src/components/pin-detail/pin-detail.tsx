import { ImagesIcon } from "lucide-react";
import type * as React from "react";
import { Link } from "react-router-dom";

import { cn } from "../../lib/utils";
import { CardContent, CardHeader, CardTitle } from "../card";
import { PagePanel } from "../page";
import styles from "./pin-detail.module.css";

export { PinDetailDescription } from "./pin-detail-description";

export type PinDetailCoverSurface = "sideSheet" | "bottomSheet" | "page";

const coverSurfaceClass: Record<PinDetailCoverSurface, string> = {
  sideSheet: styles.coverSideSheet,
  bottomSheet: styles.coverBottomSheet,
  page: styles.coverPage,
};

/**
 * The pin's cover photo across the top of its details, edge to edge. Without
 * `src` it holds the photo's place while its address is being signed.
 */
export function PinDetailCover({
  src,
  alt,
  surface = "sideSheet",
  photoCount = 1,
  onOpen,
  actions,
  caption,
  captionEnd,
  captionPlain = false,
}: {
  src?: string | null;
  alt: string;
  surface?: PinDetailCoverSurface;
  /** Photos on the pin; more than one shows a count on the cover. */
  photoCount?: number;
  onOpen?: () => void;
  /** Buttons over the top right corner (close, open page, edit). */
  actions?: React.ReactNode;
  /** Text over the bottom left of the photo; takes the place of the count. */
  caption?: React.ReactNode;
  /** Controls over the bottom right, beside the caption. */
  captionEnd?: React.ReactNode;
  /** The caption brings its own surface (badges), so the photo is not darkened. */
  captionPlain?: boolean;
}) {
  const hasCaption = Boolean(src && (caption || captionEnd));
  return (
    <div
      className={cn(styles.cover, coverSurfaceClass[surface])}
      data-bottom-sheet-bleed={surface === "bottomSheet" ? "" : undefined}
    >
      {/* First, so a sheet that opens puts its focus on these, not the photo. */}
      {actions ? <div className={styles.coverActions}>{actions}</div> : null}
      {src ? (
        <button
          type="button"
          className={styles.coverOpen}
          aria-label={
            photoCount > 1 ? `Open photos (${photoCount})` : "Open photo"
          }
          onClick={onOpen}
        >
          <img className={styles.coverImage} src={src} alt={alt} />
        </button>
      ) : (
        <div className={styles.coverPlaceholder} aria-hidden />
      )}
      {hasCaption ? (
        <div
          className={cn(
            styles.coverCaption,
            captionPlain && styles.coverCaptionPlain,
          )}
        >
          <div className={styles.coverCaptionMain}>{caption}</div>
          {captionEnd ? (
            <div className={styles.coverCaptionEnd}>{captionEnd}</div>
          ) : null}
        </div>
      ) : null}
      {src && photoCount > 1 && !hasCaption ? (
        <span className={styles.coverCount} aria-hidden>
          <ImagesIcon />
          {photoCount}
        </span>
      ) : null}
    </div>
  );
}

/** The pin's place, written over its cover photo. */
export function PinDetailCoverPlace({
  icon,
  children,
}: {
  icon?: React.ReactNode;
  children: React.ReactNode;
}) {
  return (
    <span className={styles.coverPlace}>
      {icon}
      <span className={styles.badgeText}>{children}</span>
    </span>
  );
}

/** The pin's title, written over its cover photo. */
export function PinDetailCoverTitle({
  children,
}: {
  children: React.ReactNode;
}) {
  return <h2 className={styles.coverTitle}>{children}</h2>;
}

/** Days, weather or place as one quiet line above the pin's text. */
export function PinDetailMeta({ children }: { children: React.ReactNode }) {
  return <p className={styles.meta}>{children}</p>;
}

/** Keeps the quiet line close to the text it introduces. */
export function PinDetailText({ children }: { children: React.ReactNode }) {
  return <div className={styles.textBlock}>{children}</div>;
}

/**
 * Close, open page and edit for a pin without a cover photo: a row of their
 * own above the title, so the title keeps its width.
 */
export function PinDetailTopActions({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.topActions}>{children}</div>;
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

/** @deprecated Use `PagePanel` — same component, shared page shell. */
export const PinDetailCard = PagePanel;

export function PinDetailHeader({ children }: { children: React.ReactNode }) {
  return <CardHeader className={styles.detailHeader}>{children}</CardHeader>;
}

/** Title row with actions on the right; subtitle belongs below this row. */
export function PinDetailHeaderMain({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.detailHeaderMain}>{children}</div>;
}

export function PinDetailTitle({ children }: { children: React.ReactNode }) {
  return <CardTitle className={styles.detailTitle}>{children}</CardTitle>;
}

export function PinDetailSubtitle({ children }: { children: React.ReactNode }) {
  return <p className={styles.detailSubtitle}>{children}</p>;
}

/** Stacked subtitle rows (dates, location/weather, enrichment). */
export function PinDetailSubtitleStack({
  rows,
}: {
  rows: (React.ReactNode | null | undefined | false)[];
}) {
  const filtered = rows.filter(
    (row) => row != null && row !== "" && row !== false,
  );
  if (filtered.length === 0) return null;
  return (
    <div className={styles.detailSubtitleStack}>
      {filtered.map((row, index) => (
        <p key={index} className={styles.detailSubtitle}>
          {row}
        </p>
      ))}
    </div>
  );
}

export function PinDetailTagRow({ children }: { children: React.ReactNode }) {
  return <div className={styles.tagRow}>{children}</div>;
}

export function PinDetailActions({ children }: { children: React.ReactNode }) {
  return <div className={styles.detailActions}>{children}</div>;
}

/** Plugin and edit actions below the title when the header is crowded. */
export function PinDetailActionRow({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.detailActionRow}>{children}</div>;
}

export function PinDetailContent({ children }: { children: React.ReactNode }) {
  return <CardContent className={styles.detailContent}>{children}</CardContent>;
}

/** Subtitle row with optional trailing controls (e.g. compact trip nav). */
export function PinDetailSubtitleNavRow({
  children,
  trailing,
}: {
  children: React.ReactNode;
  trailing?: React.ReactNode;
}) {
  if (!children && !trailing) return null;
  return (
    <div className={styles.subtitleNavRow}>
      {children ? (
        <div className={styles.subtitleNavRowMain}>{children}</div>
      ) : null}
      {trailing ? (
        <div className={styles.subtitleNavRowTrailing}>{trailing}</div>
      ) : null}
    </div>
  );
}

export function PinDetailPhotoRow({ children }: { children: React.ReactNode }) {
  return <div className={styles.photoRow}>{children}</div>;
}

export function PinDetailPhotoPlaceholder({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.photoPlaceholder}>{children}</div>;
}

export function PinDetailInsetMapLink({
  to,
  children,
  ariaLabel,
}: {
  to: string;
  children: React.ReactNode;
  ariaLabel: string;
}) {
  return (
    <Link to={to} className={styles.insetMapLink} aria-label={ariaLabel}>
      {children}
    </Link>
  );
}

export function PinDetailInsetMap({ children }: { children: React.ReactNode }) {
  return <div className={styles.insetMap}>{children}</div>;
}

export function PinDetailInsetMapCanvas({
  containerRef,
}: {
  containerRef?: React.Ref<HTMLDivElement>;
}) {
  return (
    <div
      ref={containerRef}
      data-curolia-pin-map
      className={styles.insetMapCanvas}
    />
  );
}

export const pinDetailStyles = styles;
