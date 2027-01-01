import {
  memo,
  useEffect,
  useRef,
  type CSSProperties,
  type WheelEvent,
} from "react";

import { cn } from "../../lib/utils";
import { MapMarker } from "../map-marker";
import { SizedImage } from "../sized-image";
import styles from "./pin-timeline.module.css";

export type PinTimelineItem = {
  id: string;
  title: string;
  dateLabel?: string;
  photoUrl?: string | null;
  /** Shown instead of a photo. */
  emoji?: string | null;
  color: string | null;
  /** Heading above the item, for the first one of a period. */
  periodLabel?: string;
  /** Empty stretch of the line before the item, in rem. */
  gapRem?: number;
  /** The stretch before the item stands for more time than it shows. */
  gapShortened?: boolean;
  /** Not on the line, e.g. because it has no date. */
  offLine?: boolean;
};

function prefersReducedMotion(): boolean {
  return window.matchMedia("(prefers-reduced-motion: reduce)").matches;
}

const PinTimelineEntry = memo(function PinTimelineEntry({
  item,
  active,
  onSelect,
  onHover,
  onHoverEnd,
}: {
  item: PinTimelineItem;
  active: boolean;
  onSelect: (id: string) => void;
  onHover?: (id: string) => void;
  onHoverEnd?: () => void;
}) {
  const style = {
    "--pin-timeline-gap": `${item.gapRem ?? 0}rem`,
    ...(item.color ? { "--pin-timeline-color": item.color } : {}),
  } as CSSProperties;

  return (
    <li
      className={cn(styles.item, item.offLine && styles.itemOffLine)}
      style={style}
      data-timeline-pin-id={item.id}
      data-active={active || undefined}
    >
      <span className={styles.period}>{item.periodLabel}</span>
      <button
        type="button"
        className={styles.card}
        aria-current={active ? "true" : undefined}
        onClick={() => onSelect(item.id)}
        onPointerEnter={(event) => {
          // A tap also "enters"; it selects the pin instead.
          if (event.pointerType === "mouse") onHover?.(item.id);
        }}
        onPointerLeave={(event) => {
          if (event.pointerType === "mouse") onHoverEnd?.();
        }}
      >
        <span className={styles.media}>
          {item.photoUrl ? (
            <SizedImage
              className={styles.photo}
              src={item.photoUrl}
              size="small"
              alt=""
              loading="lazy"
              decoding="async"
              draggable={false}
            />
          ) : (
            <MapMarker emoji={item.emoji} fill={item.color} />
          )}
        </span>
        <span className={styles.title}>{item.title}</span>
        <span className={styles.axis} aria-hidden>
          <span
            className={cn(styles.gap, item.gapShortened && styles.gapShortened)}
          />
          <span className={styles.dot} />
        </span>
        <span className={styles.date}>{item.dateLabel}</span>
      </button>
    </li>
  );
});

/** Pins in order of date on a horizontal line; fills the height of its parent. */
export function PinTimeline({
  items,
  activeId = null,
  onSelect,
  onHover,
  onHoverEnd,
  ariaLabel = "Timeline",
}: {
  items: PinTimelineItem[];
  activeId?: string | null;
  /** Keep the handlers stable, so long timelines do not render again on every hover. */
  onSelect: (id: string) => void;
  onHover?: (id: string) => void;
  onHoverEnd?: () => void;
  ariaLabel?: string;
}) {
  const scrollRef = useRef<HTMLDivElement>(null);
  const mountedRef = useRef(false);

  useEffect(() => {
    const instant = !mountedRef.current || prefersReducedMotion();
    mountedRef.current = true;
    const scroller = scrollRef.current;
    if (!scroller || !activeId) return;
    const card = scroller.querySelector(
      `[data-timeline-pin-id="${CSS.escape(activeId)}"] > button`,
    );
    if (!card) return;
    const view = scroller.getBoundingClientRect();
    const box = card.getBoundingClientRect();
    if (box.left >= view.left && box.right <= view.right) return;
    scroller.scrollBy({
      left: box.left + box.width / 2 - (view.left + view.width / 2),
      behavior: instant ? "instant" : "smooth",
    });
  }, [activeId]);

  // Lets a plain mouse wheel move along the line.
  const onWheel = (event: WheelEvent<HTMLDivElement>) => {
    if (event.shiftKey || event.ctrlKey) return;
    if (Math.abs(event.deltaY) <= Math.abs(event.deltaX)) return;
    const lineHeight = event.deltaMode === 1 ? 32 : 1;
    event.currentTarget.scrollLeft += event.deltaY * lineHeight;
  };

  return (
    <div
      ref={scrollRef}
      className={styles.root}
      role="region"
      aria-label={ariaLabel}
      onWheel={onWheel}
    >
      <ol className={styles.track}>
        {items.map((item) => (
          <PinTimelineEntry
            key={item.id}
            item={item}
            active={item.id === activeId}
            onSelect={onSelect}
            onHover={onHover}
            onHoverEnd={onHoverEnd}
          />
        ))}
      </ol>
    </div>
  );
}

export function PinTimelineEmpty({ children }: { children: string }) {
  return <p className={styles.empty}>{children}</p>;
}
