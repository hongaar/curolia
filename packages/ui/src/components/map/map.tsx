import * as React from "react";
import { ChevronUp } from "lucide-react";
import { useLayoutEffect, useRef, useState } from "react";

import { cn } from "../../lib/utils";
import styles from "./map.module.css";

export function MapPageRoot({ children }: { children: React.ReactNode }) {
  return <div className={styles.root}>{children}</div>;
}

export function MapLayer({
  children,
  panelRightWidth,
  timeline,
}: {
  children: React.ReactNode;
  panelRightWidth?: string;
  /** From `useMapTimelinePhase`, for a map with a `MapTimelineHandle`. */
  timeline?: MapTimelinePhase;
}) {
  return (
    <div
      className={styles.mapLayer}
      data-timeline={timeline}
      data-curolia-map-layer
      style={
        panelRightWidth
          ? ({ "--map-panel-right": panelRightWidth } as React.CSSProperties)
          : undefined
      }
    >
      {children}
    </div>
  );
}

export type MapTimelinePhase =
  "collapsed" | "expanding" | "expanded" | "collapsing";

const TIMELINE_DOCK_ID = "map-timeline";
const TIMELINE_ANIMATION_MS = 240;
const TIMELINE_SWIPE_PX = 16;

/**
 * Steps of opening and closing the timeline below the map. The map only gets
 * smaller once the timeline has slid in, and larger again before it slides out:
 * resizing the map on every frame is slow.
 */
export function useMapTimelinePhase(expanded: boolean): MapTimelinePhase {
  const [phase, setPhase] = useState<MapTimelinePhase>(
    expanded ? "expanded" : "collapsed",
  );
  const settled = expanded ? "expanded" : "collapsed";
  const moving = expanded ? "expanding" : "collapsing";
  if (phase !== settled && phase !== moving) setPhase(moving);

  useLayoutEffect(() => {
    if (phase !== moving) return;
    const timer = window.setTimeout(
      () => setPhase(settled),
      prefersReducedPanelMotion() ? 0 : TIMELINE_ANIMATION_MS,
    );
    return () => clearTimeout(timer);
  }, [phase, moving, settled]);

  return phase;
}

/** Row below the map; render it next to `<MapLayer timeline>`, unless collapsed. */
export function MapTimelineDock({
  children,
  phase,
}: {
  children: React.ReactNode;
  phase: MapTimelinePhase;
}) {
  return (
    <div
      id={TIMELINE_DOCK_ID}
      className={styles.timelineDock}
      data-timeline={phase}
    >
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

  return (
    <button
      type="button"
      className={styles.timelineHandle}
      data-map-timeline-handle
      aria-expanded={expanded}
      aria-controls={expanded ? TIMELINE_DOCK_ID : undefined}
      onPointerDown={(event) => {
        startYRef.current = event.clientY;
        swipedRef.current = false;
        event.currentTarget.setPointerCapture(event.pointerId);
      }}
      onPointerMove={(event) => {
        const startY = startYRef.current;
        if (startY === null) return;
        const deltaY = event.clientY - startY;
        if (Math.abs(deltaY) < TIMELINE_SWIPE_PX) return;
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
      <ChevronUp className={styles.timelineHandleIcon} aria-hidden />
      {label}
    </button>
  );
}

const BLOG_SIDE_PANEL_SCRIM_MS = 220;
export const MAP_BLOG_SIDE_PANEL_ANIMATION_MS = 240;

function prefersReducedPanelMotion(): boolean {
  return (
    typeof window !== "undefined" &&
    window.matchMedia("(prefers-reduced-motion: reduce)").matches
  );
}

export const MapBlogSidePanel = React.forwardRef<
  HTMLDivElement,
  {
    children: React.ReactNode;
    /** When false, plays slide-out then unmounts. Defaults to true for static layouts. */
    show?: boolean;
    /** Called after the slide-in animation completes. */
    onEntered?: () => void;
    /** Called after the slide-out animation completes. */
    onClosed?: () => void;
  }
>(function MapBlogSidePanel(
  { children, show = true, onEntered, onClosed },
  ref,
) {
  const [mounted, setMounted] = useState(show);
  const [entering, setEntering] = useState(show);
  const [exiting, setExiting] = useState(false);
  const onEnteredRef = useRef(onEntered);
  const onClosedRef = useRef(onClosed);
  onEnteredRef.current = onEntered;
  onClosedRef.current = onClosed;

  useLayoutEffect(() => {
    const motionMs = prefersReducedPanelMotion()
      ? 0
      : MAP_BLOG_SIDE_PANEL_ANIMATION_MS;
    if (show) {
      setMounted(true);
      setExiting(false);
      setEntering(true);
      const timer = window.setTimeout(() => {
        setEntering(false);
        onEnteredRef.current?.();
      }, motionMs);
      return () => clearTimeout(timer);
    }
    if (!mounted) return;
    setEntering(false);
    setExiting(true);
    const timer = window.setTimeout(() => {
      setMounted(false);
      setExiting(false);
      onClosedRef.current?.();
    }, motionMs);
    return () => clearTimeout(timer);
  }, [show, mounted]);

  if (!mounted) return null;

  return (
    <div
      ref={ref}
      data-map-content-side-panel
      className={cn(
        styles.blogSidePanel,
        entering && styles.blogSidePanelEnter,
        exiting && styles.blogSidePanelExit,
      )}
    >
      {children}
    </div>
  );
});

export function MapBlogSidePanelScroll({
  children,
  ref,
}: {
  children: React.ReactNode;
  ref?: React.Ref<HTMLDivElement>;
}) {
  return (
    <div ref={ref} className={styles.blogSidePanelScroll}>
      {children}
    </div>
  );
}

export function MapBlogSidePanelContent({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.blogSidePanelContent}>{children}</div>;
}

export function MapBlogSidePanelPinBody({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.blogSidePanelPinBody}>{children}</div>;
}

/** Full-width header region above the gallery grid in the map side panel. */
export function MapBlogSidePanelGalleryHeader({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.blogSidePanelGalleryHeader}>{children}</div>;
}

/** Photo gallery region within the blog side panel (respects panel scroll padding). */
export function MapBlogSidePanelGallery({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.blogSidePanelGallery}>{children}</div>;
}

/** Match `--map-panel-pin-highlight-bleed` (space-4 − 2px @ 16px root). */
export const MAP_PANEL_PIN_HIGHLIGHT_BLEED_PX = 10;

/** Match `--map-panel-pin-highlight-scroll-gap` (space-10 @ 16px root). */
export const MAP_PANEL_PIN_HIGHLIGHT_SCROLL_GAP_PX = 20;

export const MAP_PANEL_PIN_SCROLL_TOP_MARGIN_PX =
  MAP_PANEL_PIN_HIGHLIGHT_BLEED_PX + MAP_PANEL_PIN_HIGHLIGHT_SCROLL_GAP_PX;

export function MapBlogSidePanelScrim({
  onDismiss,
  show,
}: {
  onDismiss: () => void;
  show: boolean;
}) {
  const [mounted, setMounted] = useState(show);
  const [active, setActive] = useState(false);

  useLayoutEffect(() => {
    if (show) {
      setMounted(true);
      const raf = requestAnimationFrame(() => setActive(true));
      return () => cancelAnimationFrame(raf);
    }
    setActive(false);
    const timer = window.setTimeout(
      () => setMounted(false),
      BLOG_SIDE_PANEL_SCRIM_MS,
    );
    return () => clearTimeout(timer);
  }, [show]);

  if (!mounted) return null;

  return (
    <button
      type="button"
      className={cn(
        styles.blogSidePanelScrim,
        active && styles.blogSidePanelScrimActive,
      )}
      aria-label="Close pin details"
      onClick={onDismiss}
    />
  );
}

export const MapSidePanel = React.forwardRef<
  HTMLDivElement,
  {
    children: React.ReactNode;
    /** Slide-in when the user selects a map marker; omit on URL restore / navigation. */
    animateIn?: boolean;
    /** Child regions own scrolling (e.g. sticky footer + scrollable body). */
    containBody?: boolean;
  }
>(function MapSidePanel(
  { children, animateIn = false, containBody = false },
  ref,
) {
  return (
    <div
      ref={ref}
      className={cn(
        styles.sidePanel,
        containBody && styles.sidePanelContain,
        animateIn && styles.sidePanelEnter,
      )}
    >
      {children}
    </div>
  );
});

export function MapVignette() {
  return <div className={styles.vignette} aria-hidden />;
}

export function MapHost({ children }: { children: React.ReactNode }) {
  return <div className={styles.mapHost}>{children}</div>;
}

export function MapControlsLayer({ children }: { children: React.ReactNode }) {
  return <div className={styles.controlsLayer}>{children}</div>;
}

export function MapControlsTopLeft({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.controlsTopLeft}>{children}</div>;
}

/** Vertical stack of map controls (map picker, explore) at top-left. */
export function MapControlsTopLeftStack({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.controlsTopLeftStack}>{children}</div>;
}

/** Two-row shell for map picker + view switcher, and explore categories. */
export function MapSecondaryToolbarShell({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.secondaryToolbar}>{children}</div>;
}

export function MapSecondaryToolbarNav({
  children,
  placement = "top-left",
}: {
  children: React.ReactNode;
  placement?: "top-left" | "bottom-center";
}) {
  return (
    <div className={styles.secondaryToolbarNav} data-placement={placement}>
      {children}
    </div>
  );
}

export function MapSecondaryToolbarExplore({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.secondaryToolbarExplore}>{children}</div>;
}

export function MapControlsTopRight({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.controlsTopRight}>{children}</div>;
}

export function MapControlsBottomRight({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.controlsBottomRight}>{children}</div>;
}

/** Vertical stack of map controls (tags, toolbar, FAB) at bottom-right. */
export function MapControlsBottomStack({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.controlsBottomStack}>{children}</div>;
}

/** Floating control anchored to the bottom center of the map/blog view. */
export function MapControlsBottomCenter({
  children,
}: {
  children: React.ReactNode;
}) {
  return <div className={styles.controlsBottomCenter}>{children}</div>;
}

export function MapPlacementHint({ children }: { children: React.ReactNode }) {
  return (
    <div className={styles.placementHint}>
      <p className={styles.placementHintText}>{children}</p>
    </div>
  );
}

export function MapCanvas({
  placementMode = false,
  containerRef,
}: {
  placementMode?: boolean;
  containerRef?: React.Ref<HTMLDivElement>;
}) {
  return (
    <div
      ref={containerRef}
      data-curolia-pin-map
      className={
        placementMode
          ? `${styles.mapCanvas} ${styles.mapCanvasPlacement}`
          : styles.mapCanvas
      }
    />
  );
}

/** Line from a blog pin title to its map marker (viewport coordinates). */
export function MapBlogPinConnector({
  x1,
  y1,
  x2,
  y2,
}: {
  x1: number;
  y1: number;
  x2: number;
  y2: number;
}) {
  return (
    <svg
      className={styles.blogPinConnector}
      aria-hidden
      xmlns="http://www.w3.org/2000/svg"
    >
      <line
        className={styles.blogPinConnectorLine}
        x1={x1}
        y1={y1}
        x2={x2}
        y2={y2}
      />
    </svg>
  );
}

function connectorColorStyle(color?: string): React.CSSProperties | undefined {
  return color
    ? ({ "--map-pin-connector-color": color } as React.CSSProperties)
    : undefined;
}

/** Blog segment portaled into the side panel (panel-local coordinates) — below pin content and gallery. */
export function MapBlogPinConnectorInPanel({
  x1,
  y1,
  x2,
  y2,
  color,
}: {
  x1: number;
  y1: number;
  x2: number;
  y2: number;
  /** Line hue (e.g. tag color); lightness is clamped for contrast. Defaults to primary. */
  color?: string;
}) {
  return (
    <svg
      className={styles.blogPinConnectorInPanel}
      data-pin-connector="panel"
      style={connectorColorStyle(color)}
      aria-hidden
      xmlns="http://www.w3.org/2000/svg"
    >
      <line
        className={styles.blogPinConnectorLine}
        x1={x1}
        y1={y1}
        x2={x2}
        y2={y2}
      />
    </svg>
  );
}

/** Map-local segment — portaled into the map canvas, below pin markers. */
export function MapBlogPinConnectorMap({
  x1,
  y1,
  x2,
  y2,
  color,
}: {
  x1: number;
  y1: number;
  x2: number;
  y2: number;
  /** Line hue (e.g. tag color); lightness is clamped for contrast. Defaults to primary. */
  color?: string;
}) {
  return (
    <svg
      className={styles.blogPinConnectorMap}
      data-pin-connector="map"
      style={connectorColorStyle(color)}
      aria-hidden
      xmlns="http://www.w3.org/2000/svg"
    >
      <line
        className={styles.blogPinConnectorLine}
        x1={x1}
        y1={y1}
        x2={x2}
        y2={y2}
      />
    </svg>
  );
}

export const mapStyles = styles;
