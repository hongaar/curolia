import {
  Globe,
  Link as LinkIcon,
  Lock,
  MapPin,
  Plus,
  Users,
} from "lucide-react";
import type * as React from "react";
import {
  useCallback,
  useEffect,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { Link } from "react-router-dom";

import { AuthorRow } from "../author-row";
import { Card } from "../card";
import { CardMeta, CardMetaItem } from "../card-meta";
import { loadCoverAccentFromUrl } from "./map-card-cover-accent";
import {
  coverAspectRatioCss,
  deterministicAccentColor,
  deterministicEmojiAspectRatio,
  normalizeCoverAspectRatio,
} from "./map-card-layout";
import { SizedImage } from "../sized-image";
import { resizedImageUrl } from "../../lib/image-sizes";
import styles from "./map-card.module.css";
import { useMasonryLayout } from "./use-masonry-layout";

export type MapCardVisibility = "private" | "public" | "unlisted" | "shared";

const VISIBILITY_META: Record<
  MapCardVisibility,
  { label: string; Icon: typeof Lock }
> = {
  private: { label: "Only me", Icon: Lock },
  public: { label: "Public", Icon: Globe },
  unlisted: { label: "Unlisted", Icon: LinkIcon },
  shared: { label: "Shared", Icon: Users },
};

function MapCardVisibilityBadge({
  visibility,
  compact = false,
}: {
  visibility: MapCardVisibility;
  compact?: boolean;
}) {
  const { label, Icon } = VISIBILITY_META[visibility];

  return (
    <span
      className={
        compact ? styles.visibilityBadgeCompact : styles.visibilityBadge
      }
      aria-label={label}
      title={label}
    >
      <Icon className={styles.visibilityIcon} aria-hidden />
      {compact ? null : <span className={styles.visibilityLabel}>{label}</span>}
    </span>
  );
}

/** Cards of different heights, in order from left to right, then top to bottom. */
export function MapCardMasonryGrid({
  children,
  columns = 3,
}: {
  children: React.ReactNode;
  /** Max columns at the 80rem breakpoint: profile grid uses 3, home feed 4. Both grow further on very wide screens. */
  columns?: 3 | 4;
}) {
  const gridRef = useMasonryLayout();
  return (
    <div
      ref={gridRef}
      className={styles.masonry}
      data-columns={columns === 4 ? "4" : undefined}
    >
      {children}
    </div>
  );
}

export function MapCardRowSection({
  title,
  children,
}: {
  title: React.ReactNode;
  children: React.ReactNode;
}) {
  return (
    <section className={styles.rowSection}>
      <h2 className={styles.rowTitle}>{title}</h2>
      <div className={styles.rowScroller}>{children}</div>
    </section>
  );
}

export function MapCardRowItem({ children }: { children: React.ReactNode }) {
  return <div className={styles.rowItem}>{children}</div>;
}

export type MapCardCompactProps = {
  to: string;
  title: React.ReactNode;
  coverUrl?: string | null;
  iconEmoji?: React.ReactNode;
  subtitle?: React.ReactNode;
  visibility?: MapCardVisibility;
};

export function MapCardCompact({
  to,
  title,
  coverUrl,
  iconEmoji,
  subtitle,
  visibility,
}: MapCardCompactProps) {
  const hasCover = Boolean(coverUrl?.trim());

  return (
    <Link to={to} className={styles.compact}>
      <div className={styles.compactThumb}>
        {visibility ? (
          <MapCardVisibilityBadge visibility={visibility} compact />
        ) : null}
        {hasCover ? (
          <SizedImage
            src={coverUrl!}
            size="medium"
            alt=""
            className={styles.compactThumbImage}
          />
        ) : (
          <div className={styles.compactEmojiArt} aria-hidden>
            <span className={styles.compactEmojiBackdrop}>{iconEmoji}</span>
            <span className={styles.compactEmojiMark}>{iconEmoji}</span>
          </div>
        )}
      </div>
      <div className={styles.compactText}>
        <p className={styles.compactTitle}>{title}</p>
        {subtitle ? <p className={styles.compactSubtitle}>{subtitle}</p> : null}
      </div>
    </Link>
  );
}

export function MapCardStreamPanel({
  title,
  children,
  empty,
}: {
  title: React.ReactNode;
  children: React.ReactNode;
  empty?: React.ReactNode;
}) {
  return (
    <section className={styles.streamPanel}>
      <h2 className={styles.streamHeader}>{title}</h2>
      {empty ? empty : <div className={styles.streamScroller}>{children}</div>}
    </section>
  );
}

export function MapCardStreamItem({ children }: { children: React.ReactNode }) {
  return <div className={styles.streamItem}>{children}</div>;
}

export type MapCardProps = {
  to: string;
  title: React.ReactNode;
  /** Optional short map blurb. */
  description?: React.ReactNode;
  /** Small avatar shown beside the author name. */
  authorAvatar?: React.ReactNode;
  /** Author display name beside the avatar. */
  authorName?: React.ReactNode;
  coverUrl?: string | null;
  /** Shown when there is no cover image. */
  iconEmoji?: React.ReactNode;
  /** Stable id used to pick a deterministic emoji-card aspect ratio. */
  layoutSeed?: string;
  /** Pin count label, e.g. "12 pins". */
  pinCountLabel?: React.ReactNode;
  /** Relative update label, e.g. "Updated 3d ago". */
  updatedLabel?: React.ReactNode;
  visibility?: MapCardVisibility;
};

export function MapCard({
  to,
  title,
  description,
  authorAvatar,
  authorName,
  coverUrl,
  iconEmoji,
  layoutSeed,
  pinCountLabel,
  updatedLabel,
  visibility,
}: MapCardProps) {
  const hasCover = Boolean(coverUrl?.trim());
  const hasMeta = Boolean(pinCountLabel || updatedLabel);
  const showAuthor = Boolean(authorAvatar || authorName);
  const showInsetIcon = hasCover && Boolean(iconEmoji);
  const [coverAspectRatio, setCoverAspectRatio] = useState<number | null>(null);
  const [coverAccentColor, setCoverAccentColor] = useState<string | null>(null);
  const coverImageRef = useRef<HTMLImageElement>(null);

  const syncCoverAspectRatio = useCallback((image: HTMLImageElement) => {
    const { naturalWidth, naturalHeight } = image;
    if (naturalWidth <= 0 || naturalHeight <= 0) return;
    setCoverAspectRatio(normalizeCoverAspectRatio(naturalWidth, naturalHeight));
  }, []);

  useLayoutEffect(() => {
    setCoverAspectRatio(null);
    if (!hasCover) return;

    const image = coverImageRef.current;
    if (image?.complete && image.naturalWidth > 0) {
      syncCoverAspectRatio(image);
    }
  }, [coverUrl, hasCover, syncCoverAspectRatio]);

  useEffect(() => {
    setCoverAccentColor(null);
    if (!showInsetIcon || !hasCover || !coverUrl?.trim()) return;

    const small = resizedImageUrl(coverUrl, "small");
    return loadCoverAccentFromUrl(
      typeof small === "string" ? small : coverUrl,
      (accent) => {
        if (accent) setCoverAccentColor(accent);
      },
      typeof window !== "undefined"
        ? window.location.origin
        : "http://localhost",
    );
  }, [coverUrl, hasCover, showInsetIcon]);

  const seed = layoutSeed ?? title?.toString() ?? "map";

  const emojiAspectRatio = useMemo(
    () => deterministicEmojiAspectRatio(seed),
    [seed],
  );

  const insetAccentColor = coverAccentColor ?? deterministicAccentColor(seed);

  const coverStyle = hasCover
    ? coverAspectRatio != null
      ? { aspectRatio: coverAspectRatioCss(coverAspectRatio) }
      : undefined
    : { aspectRatio: emojiAspectRatio };

  return (
    <article className={styles.itemWrap}>
      <Card
        interactive
        render={<Link to={to} />}
        className={styles.card}
        data-has-cover={hasCover ? "true" : "false"}
        data-has-inset-icon={showInsetIcon ? "true" : "false"}
        data-aspect-ready={
          hasCover ? (coverAspectRatio != null ? "true" : "false") : "true"
        }
      >
        <div className={styles.cover} style={coverStyle}>
          {visibility ? (
            <MapCardVisibilityBadge visibility={visibility} />
          ) : null}
          {hasCover ? (
            <SizedImage
              ref={coverImageRef}
              src={coverUrl!}
              size="medium"
              alt=""
              className={styles.coverImage}
              onLoad={(event) => syncCoverAspectRatio(event.currentTarget)}
            />
          ) : (
            <div className={styles.coverEmojiArt} aria-hidden>
              <span className={styles.coverEmojiBackdrop}>{iconEmoji}</span>
              <span className={styles.coverEmojiMark}>
                <span className={styles.coverEmojiMarkCircle}>{iconEmoji}</span>
              </span>
            </div>
          )}
        </div>
        <div className={styles.body}>
          {showInsetIcon ? (
            <div
              className={styles.insetIcon}
              style={{ backgroundColor: insetAccentColor }}
              aria-hidden
            >
              {iconEmoji}
            </div>
          ) : null}
          <h3 className={styles.title}>{title}</h3>
          {showAuthor ? (
            <AuthorRow avatar={authorAvatar} name={authorName} />
          ) : null}
          {description ? (
            <p className={styles.description}>{description}</p>
          ) : null}
          {hasMeta ? (
            <CardMeta>
              {pinCountLabel ? (
                <CardMetaItem icon={<MapPin aria-hidden />}>
                  {pinCountLabel}
                </CardMetaItem>
              ) : null}
              {updatedLabel ? (
                <CardMetaItem>{updatedLabel}</CardMetaItem>
              ) : null}
            </CardMeta>
          ) : null}
        </div>
      </Card>
    </article>
  );
}

export function MapCoverPreview({
  coverUrl,
  iconEmoji,
}: {
  coverUrl?: string | null;
  iconEmoji?: React.ReactNode;
}) {
  return (
    <div className={styles.coverPreview}>
      {coverUrl ? (
        <SizedImage
          src={coverUrl}
          size="medium"
          alt=""
          className={styles.coverPreviewImage}
        />
      ) : (
        <span className={styles.coverPreviewFallback} aria-hidden>
          {iconEmoji}
        </span>
      )}
    </div>
  );
}

/** Action tile shaped like a masonry card (dashed outline, accent icon) for creating a map. */
export function MapCardCreateAction({
  label,
  description,
  onClick,
}: {
  label: React.ReactNode;
  description?: React.ReactNode;
  onClick: () => void;
}) {
  return (
    <div className={styles.itemWrap}>
      <button type="button" className={styles.createCard} onClick={onClick}>
        <span className={styles.createIcon} aria-hidden>
          <Plus />
        </span>
        <span className={styles.createLabel}>{label}</span>
        {description ? (
          <span className={styles.createDescription}>{description}</span>
        ) : null}
      </button>
    </div>
  );
}

export function MapCardEmptyState({ children }: { children: React.ReactNode }) {
  return <p className={styles.empty}>{children}</p>;
}
