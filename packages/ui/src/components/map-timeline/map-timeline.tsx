import { ChevronUp } from "lucide-react";
import * as React from "react";
import { useRef, useState } from "react";

import type { MapTimelinePhase } from "../map";
import styles from "./map-timeline.module.css";

const DOCK_ID = "map-timeline";
const SWIPE_PX = 16;

/** Row below the map; render it next to `<MapLayer timeline>`, unless collapsed. */
export function MapTimelineDock({
  children,
  phase,
}: {
  children: React.ReactNode;
  phase: MapTimelinePhase;
}) {
  return (
    <div id={DOCK_ID} className={styles.dock} data-timeline={phase}>
      {children}
    </div>
  );
}

/** Tab at the bottom center of the map that opens and closes the timeline by a tap or a swipe. */
export function MapTimelineHandle({
  expanded,
  onExpandedChange,
  label = "Timeline",
}: {
  expanded: boolean;
  onExpandedChange: (expanded: boolean) => void;
  label?: string;
}) {
  const startYRef = useRef<number | null>(null);
  const swipedRef = useRef(false);
  // Shown on a timeline that is already open, it slides in with the panel.
  const [slideIn, setSlideIn] = useState(expanded);
  if (slideIn && !expanded) setSlideIn(false);

  return (
    <button
      type="button"
      className={styles.handle}
      data-map-timeline-handle
      data-slide-in={slideIn ? "" : undefined}
      aria-expanded={expanded}
      aria-controls={expanded ? DOCK_ID : undefined}
      onPointerDown={(event) => {
        startYRef.current = event.clientY;
        swipedRef.current = false;
        event.currentTarget.setPointerCapture(event.pointerId);
      }}
      onPointerMove={(event) => {
        const startY = startYRef.current;
        if (startY === null) return;
        const deltaY = event.clientY - startY;
        if (Math.abs(deltaY) < SWIPE_PX) return;
        startYRef.current = null;
        swipedRef.current = true;
        onExpandedChange(deltaY < 0);
      }}
      onPointerUp={() => {
        startYRef.current = null;
      }}
      onPointerCancel={() => {
        startYRef.current = null;
      }}
      onClick={(event) => {
        // The click that ends a swipe; key presses have no `detail`.
        if (swipedRef.current && event.detail > 0) return;
        onExpandedChange(!expanded);
      }}
    >
      <ChevronUp className={styles.handleIcon} aria-hidden />
      {label}
    </button>
  );
}
