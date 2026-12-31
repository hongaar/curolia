import { Fragment } from "react";

import { cn } from "../../lib/utils";
import { HoverTooltip } from "../tooltip/hover-tooltip";
import {
  tripTimelineActiveRingColor,
  tripTimelineDimmedColor,
} from "./trip-timeline-colors";
import { computeTripTimelineDayGaps } from "./trip-timeline-gaps";
import styles from "./trip-timeline.module.css";

export type TripTimelineItem = {
  id: string;
  title: string;
  color: string | null;
  date: string;
};

export function TripTimeline({
  items,
  currentId,
  onSelect,
  ariaLabel = "Trip timeline",
}: {
  items: TripTimelineItem[];
  currentId: string;
  onSelect: (id: string) => void;
  ariaLabel?: string;
}) {
  if (items.length < 2) return null;

  const dayGaps = computeTripTimelineDayGaps(items);

  return (
    <div className={styles.root} role="group" aria-label={ariaLabel}>
      <div className={styles.rail}>
        {items.map((item, index) => {
          const isActive = item.id === currentId;
          const color = item.color?.trim() || "var(--primary)";
          const dayGap = dayGaps[index] ?? 0;
          const dotColor = isActive ? color : tripTimelineDimmedColor(color);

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
                                boxShadow: `0 0 0 2px var(--card), 0 0 0 4px ${tripTimelineActiveRingColor(color)}`,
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
