import { ChevronLeft, ChevronRight, ExternalLink, X } from "lucide-react";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { createPortal } from "react-dom";

import { cn } from "../../lib/utils";
import { Button, buttonClassName } from "../button";
import { SizedImage } from "../sized-image";
import styles from "./pin-photo-lightbox.module.css";
import { usePhotoLightboxHistory } from "./use-photo-lightbox-history";
import { usePhotoSwipe } from "./use-photo-swipe";

export type PinPhotoLightboxItem = {
  id: string;
  url: string;
  originalProductUrl?: string | null;
  originalProductLabel?: string | null;
};

type PinPhotoLightboxProps = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  items: PinPhotoLightboxItem[];
  initialPhotoId?: string | null;
  title?: string;
  isLoading?: boolean;
};

export function PinPhotoLightbox({
  open,
  onOpenChange,
  items,
  initialPhotoId = null,
  title,
  isLoading = false,
}: PinPhotoLightboxProps) {
  const close = usePhotoLightboxHistory(open, () => onOpenChange(false));
  // Counts on past either end, so each step has its own slide key even when
  // photos repeat (the only other photo is both previous and next).
  const [position, setPosition] = useState(0);
  const trackRef = useRef<HTMLDivElement>(null);
  const itemsKey = useMemo(() => items.map((i) => i.id).join("|"), [items]);

  useEffect(() => {
    if (!open) return;
    if (items.length === 0) return;
    const idx = initialPhotoId
      ? items.findIndex((x) => x.id === initialPhotoId)
      : 0;
    setPosition(idx >= 0 ? idx : 0);
  }, [open, itemsKey, initialPhotoId, items]);

  const n = items.length;
  const indexAt = (p: number) => (n > 0 ? ((p % n) + n) % n : 0);
  const index = indexAt(position);
  const current = items[index];
  const hasNav = n > 1;

  const goPrev = useCallback(() => {
    setPosition((p) => p - 1);
  }, []);

  const goNext = useCallback(() => {
    setPosition((p) => p + 1);
  }, []);

  const { zoomed, touchHandlers } = usePhotoSwipe({
    trackRef,
    enabled: hasNav,
    onPrev: goPrev,
    onNext: goNext,
  });

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        e.preventDefault();
        e.stopImmediatePropagation();
        close();
      } else if (e.key === "ArrowLeft" && hasNav) {
        e.preventDefault();
        e.stopImmediatePropagation();
        goPrev();
      } else if (e.key === "ArrowRight" && hasNav) {
        e.preventDefault();
        e.stopImmediatePropagation();
        goNext();
      }
    };
    window.addEventListener("keydown", onKey, { capture: true });
    return () =>
      window.removeEventListener("keydown", onKey, { capture: true });
  }, [open, hasNav, close, goPrev, goNext]);

  useEffect(() => {
    if (!open) return;
    const prev = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => {
      document.body.style.overflow = prev;
    };
  }, [open]);

  if (!open || typeof document === "undefined") return null;

  const showEmpty = !isLoading && n === 0;

  return createPortal(
    <div
      data-slot="photo-lightbox"
      className={cn(styles.overlay, zoomed && styles.overlayZoomed)}
      role="dialog"
      aria-modal="true"
      aria-label={title ? `Photos: ${title}` : "Photo gallery"}
      {...touchHandlers}
    >
      <button
        type="button"
        className={styles.backdrop}
        aria-label="Close gallery"
        onClick={close}
      />
      <div className={styles.layout}>
        <header className={styles.header}>
          <div className={styles.headerText}>
            {title ? <p className={styles.headerTitle}>{title}</p> : null}
            {n > 0 ? (
              <p className={styles.headerCount}>
                {index + 1} / {n}
              </p>
            ) : null}
          </div>
          <div className={styles.headerActions}>
            {current?.originalProductUrl ? (
              <a
                href={current.originalProductUrl}
                target="_blank"
                rel="noopener noreferrer"
                className={buttonClassName({
                  variant: "ghost",
                  size: "icon-sm",
                  className: styles.lightButton,
                })}
                aria-label={
                  current.originalProductLabel
                    ? `Open in ${current.originalProductLabel}`
                    : "Open original"
                }
                title={
                  current.originalProductLabel
                    ? `Open in ${current.originalProductLabel} — new tab`
                    : "Open original — new tab"
                }
              >
                <ExternalLink className={styles.iconMd} />
              </a>
            ) : null}
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              className={styles.lightButton}
              aria-label="Close"
              onClick={close}
            >
              <X className={styles.iconMd} />
            </Button>
          </div>
        </header>

        <div className={styles.stage}>
          {isLoading && n === 0 ? (
            <p className={styles.stageMessage}>Loading photos…</p>
          ) : showEmpty ? (
            <p className={styles.stageMessage}>No photos to show.</p>
          ) : current ? (
            <div className={styles.stageInner}>
              {hasNav ? (
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  className={`${styles.navButton} ${styles.navButtonPrev} ${styles.lightButton}`}
                  aria-label="Previous photo"
                  onClick={(e) => {
                    e.stopPropagation();
                    goPrev();
                  }}
                >
                  <ChevronLeft className={styles.navIcon} />
                </Button>
              ) : null}
              <div ref={trackRef} className={styles.track}>
                {(hasNav ? [-1, 0, 1] : [0]).map((offset) => (
                  <div
                    key={position + offset}
                    className={cn(
                      styles.slide,
                      offset === -1 && styles.slidePrev,
                      offset === 1 && styles.slideNext,
                    )}
                    aria-hidden={offset !== 0 || undefined}
                  >
                    <SizedImage
                      src={items[indexAt(position + offset)]?.url}
                      size={zoomed && offset === 0 ? "original" : "large"}
                      preload
                      alt=""
                      className={styles.stageImage}
                      loading={offset === 0 ? "eager" : "lazy"}
                      draggable={false}
                    />
                  </div>
                ))}
              </div>
              {hasNav ? (
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  className={`${styles.navButton} ${styles.navButtonNext} ${styles.lightButton}`}
                  aria-label="Next photo"
                  onClick={(e) => {
                    e.stopPropagation();
                    goNext();
                  }}
                >
                  <ChevronRight className={styles.navIcon} />
                </Button>
              ) : null}
            </div>
          ) : null}
        </div>
      </div>
    </div>,
    document.body,
  );
}

type PinPhotoThumbProps = {
  url: string;
  alt?: string;
  size?: "md" | "lg" | "square";
  onOpen: () => void;
};

export function PinPhotoThumb({
  url,
  alt = "",
  size = "md",
  onOpen,
}: PinPhotoThumbProps) {
  return (
    <button
      type="button"
      className={cn(
        styles.thumbButton,
        size === "lg" && styles.thumbLg,
        size === "md" && styles.thumbMd,
        size === "square" && styles.thumbSquare,
      )}
      onClick={(e) => {
        e.preventDefault();
        e.stopPropagation();
        onOpen();
      }}
    >
      <SizedImage
        src={url}
        size="small"
        alt={alt}
        className={styles.thumbImage}
        draggable={false}
      />
    </button>
  );
}

export const pinPhotoLightboxStyles = styles;
