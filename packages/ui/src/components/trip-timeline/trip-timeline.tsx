import { Fragment } from "react";

import { cn } from "../../lib/utils";
import { HoverTooltip } from "../tooltip/hover-tooltip";
import { computeTripTimelineDayGaps } from "./trip-timeline-gaps";
import styles from "./trip-timeline.module.css";

export type TripTimelineItem = {
  id: string;
  title: string;
  color: string | null;
  date: string;
};

/** A longer trip shows this many stops around the current one. */
export const TRIP_TIMELINE_MAX_STOPS = 25;

/** The stops to draw: all of a short trip, else those around the current one. */
export function tripTimelineWindow(
  count: number,
  currentIndex: number,
  max = TRIP_TIMELINE_MAX_STOPS,
): { start: number; end: number } {
  if (count <= max) return { start: 0, end: count };
  const half = Math.floor(max / 2);
  const start = Math.min(
    Math.max(0, Math.max(0, currentIndex) - half),
    count - max,
  );
  return { start, end: start + max };
}

export function TripTimeline({
  items: allItems,
  currentId,
  onSelect,
  ariaLabel = "Trip timeline",
}: {
  items: TripTimelineItem[];
  currentId: string;
  onSelect: (id: string) => void;
  ariaLabel?: string;
}) {
  if (allItems.length < 2) return null;

  const { start, end } = tripTimelineWindow(
    allItems.length,
    allItems.findIndex((item) => item.id === currentId),
  );
  const items = allItems.slice(start, end);
  const dayGaps = computeTripTimelineDayGaps(items);

  return (
    <div
      className={cn(
        styles.root,
        start > 0 && styles.moreBefore,
        end < allItems.length && styles.moreAfter,
      )}
      role="group"
      aria-label={ariaLabel}
    >
      <div className={styles.rail}>
        {items.map((item, index) => {
          const isActive = item.id === currentId;
          const color = item.color?.trim() || "var(--primary)";
          const dayGap = dayGaps[index] ?? 0;
          const dotColor = color;

          return (
            <Fragment key={item.id}>
              {dayGap > 0 ? (
                <div
                  className={styles.dayGap}
                  style={{ flexGrow: dayGap }}
                  aria-hidden
                />
              ) : null}
              <div
                className={cn(
                  styles.stopSlot,
                  isActive && styles.stopSlotActive,
                )}
              >
                <HoverTooltip
                  content={item.title}
                  delay={0}
                  closeDelay={0}
                  className={styles.tooltipTrigger}
                >
                  <button
                    type="button"
                    className={styles.stopHit}
                    aria-label={`${item.title}${isActive ? " (current)" : ""}`}
                    aria-current={isActive ? "true" : undefined}
                    onClick={() => onSelect(item.id)}
                  >
                    <span
                      className={cn(
                        styles.stopCore,
                        isActive && styles.stopCoreActive,
                      )}
                      aria-hidden
                    >
                      <span
                        className={cn(styles.dot, isActive && styles.dotActive)}
                        style={
                          isActive
                            ? {
                                background: dotColor,
                                boxShadow: `0 0 0 3px var(--card), 0 0 0 5px ${color}`,
                              }
                            : { background: dotColor }
                        }
                      />
                    </span>
                  </button>
                </HoverTooltip>
              </div>
            </Fragment>
          );
        })}
      </div>
    </div>
  );
}
