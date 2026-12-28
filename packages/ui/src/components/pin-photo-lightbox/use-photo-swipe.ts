import {
  useEffect,
  useRef,
  useState,
  type RefObject,
  type TouchEvent,
} from "react";
import { flushSync } from "react-dom";

/** Movement before a touch counts as a drag, and picks its direction. */
const DRAG_SLOP_PX = 10;
/** Dragging past this share of the screen changes photo at any speed. */
const COMMIT_SCREEN_SHARE = 0.25;
/** A quicker, shorter flick changes photo too. */
const FLICK_MIN_PX = 40;
const FLICK_MIN_PX_PER_MS = 0.3;
const SETTLE_MS = 220;

type Gesture = {
  startX: number;
  startY: number;
  startTime: number;
  dx: number;
  dragging: boolean;
};

function isZoomedIn(): boolean {
  return (window.visualViewport?.scale ?? 1) > 1.01;
}

/** Whether the page is pinch-zoomed, so a drag has to pan it. */
function usePageZoomed(): boolean {
  const [zoomed, setZoomed] = useState(false);
  useEffect(() => {
    const viewport = window.visualViewport;
    if (!viewport) return;
    const update = () => setZoomed(isZoomedIn());
    update();
    viewport.addEventListener("resize", update);
    return () => viewport.removeEventListener("resize", update);
  }, []);
  return zoomed;
}

/**
 * Drag `trackRef` along with a finger and change photo on release. Neighbouring
 * photos are expected one screen width to either side of the current one.
 */
export function usePhotoSwipe({
  trackRef,
  enabled,
  onPrev,
  onNext,
}: {
  trackRef: RefObject<HTMLElement | null>;
  enabled: boolean;
  onPrev: () => void;
  onNext: () => void;
}) {
  const gestureRef = useRef<Gesture | null>(null);
  const settleRef = useRef<Animation | null>(null);
  const zoomed = usePageZoomed();

  /** Slide the track from `fromX` to its resting place. */
  const settle = (fromX: number) => {
    const track = trackRef.current;
    if (!track) return;
    track.style.transform = "";
    if (window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) return;
    settleRef.current = track.animate?.(
      [{ transform: `translateX(${fromX}px)` }, { transform: "none" }],
      { duration: SETTLE_MS, easing: "cubic-bezier(0.2, 0, 0, 1)" },
    );
  };

  const cancel = () => {
    const gesture = gestureRef.current;
    gestureRef.current = null;
    if (gesture?.dragging) settle(gesture.dx);
  };

  const onTouchStart = (e: TouchEvent) => {
    const touch = e.touches[0];
    if (!enabled || !touch || e.touches.length > 1 || isZoomedIn()) {
      cancel();
      return;
    }
    settleRef.current?.cancel();
    gestureRef.current = {
      startX: touch.clientX,
      startY: touch.clientY,
      startTime: e.timeStamp,
      dx: 0,
      dragging: false,
    };
  };

  const onTouchMove = (e: TouchEvent) => {
    const gesture = gestureRef.current;
    const touch = e.touches[0];
    if (!gesture || !touch) return;
    gesture.dx = touch.clientX - gesture.startX;
    if (!gesture.dragging) {
      const absX = Math.abs(gesture.dx);
      const absY = Math.abs(touch.clientY - gesture.startY);
      if (Math.max(absX, absY) < DRAG_SLOP_PX) return;
      if (absY >= absX) {
        gestureRef.current = null;
        return;
      }
      gesture.dragging = true;
    }
    if (trackRef.current) {
      trackRef.current.style.transform = `translateX(${gesture.dx}px)`;
    }
  };

  const onTouchEnd = (e: TouchEvent) => {
    const gesture = gestureRef.current;
    if (!gesture?.dragging) {
      gestureRef.current = null;
      return;
    }
    const { dx, startTime } = gesture;
    const distance = Math.abs(dx);
    const flicked =
      distance >= FLICK_MIN_PX &&
      distance >= FLICK_MIN_PX_PER_MS * (e.timeStamp - startTime);
    if (!flicked && distance < window.innerWidth * COMMIT_SCREEN_SHARE) {
      cancel();
      return;
    }
    gestureRef.current = null;
    // Move the photos over first, then slide on from where the finger left them.
    flushSync(dx < 0 ? onNext : onPrev);
    settle(dx - Math.sign(dx) * window.innerWidth);
  };

  return {
    zoomed,
    touchHandlers: {
      onTouchStart,
      onTouchMove,
      onTouchEnd,
      onTouchCancel: cancel,
    },
  };
}
