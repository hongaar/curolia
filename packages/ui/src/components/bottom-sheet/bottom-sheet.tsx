"use client";

import { Dialog as SheetPrimitive } from "@base-ui/react/dialog";
import * as React from "react";

import { perfProbeCount } from "../../lib/perf-probe-hook";
import { cn } from "../../lib/utils";
import { Sheet, SheetOverlay, SheetPortal, SheetTitle } from "../sheet";
import { BottomSheetDismissContext } from "./bottom-sheet-dismiss-context";
import {
  bottomSheetContentDrag,
  bottomSheetSnapCssHeight,
  bottomSheetSnapHeightPx,
  resolveBottomSheetRelease,
  type BottomSheetSnapPoint,
} from "./bottom-sheet-drag";
import styles from "./bottom-sheet.module.css";
import { useBottomSheetHistory } from "./use-bottom-sheet-history";

const DEFAULT_SNAP_POINTS: readonly BottomSheetSnapPoint[] = [
  { fraction: 0.85, maxPx: 576 },
  { fraction: 1 },
];
const DISMISS_ANIMATION_MS = 320;

/**
 * Whether every scrolling area between `target` and the sheet is at its top,
 * so that a downward swipe there has nothing to scroll.
 */
function scrolledToTop(target: Element, sheet: Element): boolean {
  for (
    let node: Element | null = target;
    node && sheet.contains(node);
    node = node.parentElement
  ) {
    if (node.scrollTop > 0) return false;
  }
  return true;
}

/** Controls that use a drag of their own, such as a slider or a map. */
const OWN_DRAG =
  'input[type="range"], [role="slider"], .maplibregl-map, [data-bottom-sheet-no-drag]';

type EnterPhase = "offscreen" | "animating" | "onscreen";

export type BottomSheetProps = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  /** Accessible label (visually hidden). */
  title: string;
  children: React.ReactNode;
  /** Transparent overlay for map contexts. */
  overlay?: "default" | "none";
  /** Push history while open so back closes the sheet. */
  syncHistoryBack?: boolean;
  /** Heights the sheet rests at, lowest first. It opens at the first one. */
  snapPoints?: readonly BottomSheetSnapPoint[];
  className?: string;
  bodyClassName?: string;
  modal?: boolean;
  /** Click/tap on the backdrop closes the sheet. */
  dismissOnOutsideClick?: boolean;
  /** Optional ref populated with the animated dismiss function. */
  dismissRef?: React.MutableRefObject<(() => void) | null>;
  /** Runs after close animation and `onOpenChange(false)` (e.g. clear URL params). */
  onExitComplete?: () => void;
  /** Keep body from scrolling; flex child fills height and scrolls internally. */
  containBody?: boolean;
  /** Optional ref to the sheet popup element (for layout measurement). */
  popupRef?: React.Ref<HTMLDivElement>;
  /** Fires when the dismiss slide-down animation begins. */
  onDismissStart?: () => void;
  /** Fires once when the enter animation reaches the on-screen snap. */
  onEnterComplete?: () => void;
};

export function BottomSheet({
  open,
  onOpenChange,
  title,
  children,
  overlay = "default",
  syncHistoryBack = true,
  snapPoints = DEFAULT_SNAP_POINTS,
  className,
  bodyClassName,
  modal = false,
  dismissOnOutsideClick = true,
  dismissRef,
  onExitComplete,
  containBody = false,
  popupRef: popupRefProp,
  onDismissStart,
  onEnterComplete,
}: BottomSheetProps) {
  const popupRef = React.useRef<HTMLDivElement | null>(null);
  const [popupNode, setPopupNode] = React.useState<HTMLDivElement | null>(null);
  const handleAreaRef = React.useRef<HTMLDivElement | null>(null);
  const setPopupRef = React.useCallback(
    (node: HTMLDivElement | null) => {
      popupRef.current = node;
      setPopupNode(node);
      if (!popupRefProp) return;
      if (typeof popupRefProp === "function") popupRefProp(node);
      else popupRefProp.current = node;
    },
    [popupRefProp],
  );
  const programmaticDismissRef = React.useRef(false);
  const closeTimerRef = React.useRef<ReturnType<typeof setTimeout> | undefined>(
    undefined,
  );
  const enterRafRef = React.useRef(0);
  const closingRef = React.useRef(false);
  const prevOpenRef = React.useRef(open);
  const prevEnterPhaseRef = React.useRef<EnterPhase>("onscreen");
  const [rendered, setRendered] = React.useState(open);
  const [sheetOpen, setSheetOpen] = React.useState(open);
  const [snapIndex, setSnapIndex] = React.useState(0);
  const [dragY, setDragY] = React.useState(0);
  const dragYRef = React.useRef(0);
  const [dragHeightPx, setDragHeightPx] = React.useState<number | null>(null);
  const dragHeightPxRef = React.useRef<number | null>(null);
  const [dragging, setDragging] = React.useState(false);
  const draggingRef = React.useRef(false);
  const [enterPhase, setEnterPhase] = React.useState<EnterPhase>("onscreen");
  const dragRef = React.useRef({
    pointerId: -1,
    startY: 0,
  });
  const outsidePointerRef = React.useRef({
    pointerId: -1,
    moved: false,
    startX: 0,
    startY: 0,
  });

  const clearCloseTimer = React.useCallback(() => {
    if (closeTimerRef.current !== undefined) {
      clearTimeout(closeTimerRef.current);
      closeTimerRef.current = undefined;
    }
  }, []);

  const clearEnterRaf = React.useCallback(() => {
    if (enterRafRef.current) {
      cancelAnimationFrame(enterRafRef.current);
      enterRafRef.current = 0;
    }
  }, []);

  const resetDrag = React.useCallback(() => {
    dragYRef.current = 0;
    setDragY(0);
    dragHeightPxRef.current = null;
    setDragHeightPx(null);
  }, []);

  const finishClose = React.useCallback(() => {
    resetDrag();
    setSnapIndex(0);
    setEnterPhase("onscreen");
    setSheetOpen(false);
    setRendered(false);
    onOpenChange(false);
    if (onExitComplete) {
      window.setTimeout(onExitComplete, 0);
    }
  }, [onOpenChange, onExitComplete, resetDrag]);

  const dismiss = React.useCallback(
    (fromDragY = 0) => {
      if (closingRef.current) return;
      onDismissStart?.();
      programmaticDismissRef.current = true;
      closingRef.current = true;
      draggingRef.current = false;
      setDragging(false);
      clearCloseTimer();
      clearEnterRaf();
      setEnterPhase("onscreen");

      const popup = popupRef.current;
      const measuredHeight =
        popup?.getBoundingClientRect().height ?? window.innerHeight;

      dragYRef.current = fromDragY;
      setDragY(fromDragY);

      requestAnimationFrame(() => {
        dragYRef.current = measuredHeight;
        setDragY(measuredHeight);
      });

      closeTimerRef.current = setTimeout(() => {
        finishClose();
      }, DISMISS_ANIMATION_MS);
    },
    [clearCloseTimer, clearEnterRaf, finishClose, onDismissStart],
  );

  const startEnterAnimation = React.useCallback(() => {
    perfProbeCount("sheetAnimationReset");
    clearEnterRaf();
    setEnterPhase("offscreen");
    enterRafRef.current = requestAnimationFrame(() => {
      enterRafRef.current = requestAnimationFrame(() => {
        enterRafRef.current = 0;
        setEnterPhase("animating");
        requestAnimationFrame(() => {
          setEnterPhase("onscreen");
        });
      });
    });
  }, [clearEnterRaf]);

  useBottomSheetHistory(
    open && rendered,
    dismiss,
    syncHistoryBack,
    programmaticDismissRef,
  );

  React.useEffect(() => {
    if (!dismissRef) return;
    dismissRef.current = () => dismiss(dragYRef.current);
    return () => {
      dismissRef.current = null;
    };
  }, [dismissRef, dismiss]);

  React.useLayoutEffect(() => {
    if (!rendered) return;
    startEnterAnimation();
    return clearEnterRaf;
  }, [rendered, startEnterAnimation, clearEnterRaf]);

  React.useEffect(() => {
    const prev = prevEnterPhaseRef.current;
    prevEnterPhaseRef.current = enterPhase;
    if (
      prev !== "onscreen" &&
      enterPhase === "onscreen" &&
      sheetOpen &&
      !closingRef.current
    ) {
      onEnterComplete?.();
    }
  }, [enterPhase, sheetOpen, onEnterComplete]);

  React.useEffect(() => {
    const prevOpen = prevOpenRef.current;
    prevOpenRef.current = open;

    if (open) {
      // Parent may still pass open=true while our dismiss animation runs — do not
      // reset closingRef until the prop drops false. A false→true transition is a
      // genuine reopen after close completed.
      if (closingRef.current) {
        if (prevOpen) return;
        closingRef.current = false;
        programmaticDismissRef.current = false;
      }
      clearCloseTimer();
      closingRef.current = false;
      programmaticDismissRef.current = false;
      setRendered(true);
      setSheetOpen(true);
      // This effect also re-runs when the parent renders new callbacks; only a
      // fresh open may move the sheet back to its first snap point.
      if (!prevOpen) {
        setSnapIndex(0);
        resetDrag();
      }
      return;
    }

    if (closingRef.current) return;

    if (rendered) {
      dismiss(dragYRef.current);
    }
  }, [open, rendered, dismiss, clearCloseTimer, resetDrag]);

  React.useEffect(() => () => clearCloseTimer(), [clearCloseTimer]);

  const snapHeightsPx = () =>
    snapPoints.map((point) =>
      bottomSheetSnapHeightPx(point, window.innerHeight),
    );

  const finishDrag = (deltaY: number) => {
    const target = resolveBottomSheetRelease({
      snapHeightsPx: snapHeightsPx(),
      startIndex: snapIndex,
      deltaY,
    });
    if (target === "dismiss") {
      dismiss(dragYRef.current);
      return;
    }
    resetDrag();
    setSnapIndex(target);
  };

  const moveDrag = (deltaY: number) => {
    const heights = snapHeightsPx();
    const wantedHeight = heights[snapIndex]! - deltaY;
    // The sheet resizes between its snap points; below the lowest one it
    // slides down at that height, on its way to being dismissed.
    const nextHeight = Math.max(
      heights[0]!,
      Math.min(wantedHeight, heights[heights.length - 1]!),
    );
    dragHeightPxRef.current = nextHeight;
    setDragHeightPx(nextHeight);
    const offset = Math.max(0, heights[0]! - wantedHeight);
    dragYRef.current = offset;
    setDragY(offset);
  };

  const canDrag = sheetOpen && enterPhase === "onscreen";

  // The touch listeners below are added once; they reach the current render
  // through this ref.
  const contentDragRef = React.useRef({ canDrag, moveDrag, finishDrag });
  React.useEffect(() => {
    contentDragRef.current = { canDrag, moveDrag, finishDrag };
  });

  // A swipe down on the content moves the sheet, as the handle does, while the
  // content is scrolled to its top. These are touch events and not pointer
  // events, because a browser that starts to scroll cancels the pointer; and
  // they are added by hand because `preventDefault()` needs a listener that is
  // not passive, which React's `onTouchMove` is.
  React.useEffect(() => {
    if (!popupNode) return;
    type Touching = {
      id: number;
      startX: number;
      startY: number;
      owner: "sheet" | "content" | "undecided";
    };
    let touching: Touching | null = null;

    const touchOf = (event: TouchEvent) =>
      Array.from(event.changedTouches).find(
        (touch) => touch.identifier === touching?.id,
      );

    const onTouchStart = (event: TouchEvent) => {
      if (touching?.owner === "sheet") return;
      touching = null;
      const target = event.target;
      if (
        event.touches.length !== 1 ||
        !(target instanceof Element) ||
        !contentDragRef.current.canDrag ||
        closingRef.current ||
        draggingRef.current ||
        handleAreaRef.current?.contains(target) ||
        target.closest(OWN_DRAG)
      ) {
        return;
      }
      const touch = event.touches[0]!;
      touching = {
        id: touch.identifier,
        startX: touch.clientX,
        startY: touch.clientY,
        owner: "undecided",
      };
    };

    const onTouchMove = (event: TouchEvent) => {
      if (!touching) return;
      const touch = touchOf(event);
      if (!touch) return;
      const deltaY = touch.clientY - touching.startY;
      if (touching.owner === "undecided") {
        // A second finger is a pinch, which is not ours.
        touching.owner =
          event.touches.length > 1
            ? "content"
            : bottomSheetContentDrag({
                deltaX: touch.clientX - touching.startX,
                deltaY,
                atTop: scrolledToTop(event.target as Element, popupNode),
              });
        if (touching.owner === "sheet") {
          draggingRef.current = true;
          setDragging(true);
        }
      }
      if (touching.owner !== "sheet") return;
      // Keeps the browser from scrolling, stretching the page or reloading it.
      if (event.cancelable) event.preventDefault();
      // Back above where it started, the finger has nothing to pull up.
      contentDragRef.current.moveDrag(Math.max(0, deltaY));
    };

    const endTouch = (event: TouchEvent, cancelled: boolean) => {
      if (!touching) return;
      const touch = touchOf(event);
      if (!touch) return;
      const { owner, startY } = touching;
      touching = null;
      if (owner !== "sheet") return;
      draggingRef.current = false;
      setDragging(false);
      if (cancelled) resetDrag();
      else {
        contentDragRef.current.finishDrag(Math.max(0, touch.clientY - startY));
      }
    };
    const onTouchEnd = (event: TouchEvent) => endTouch(event, false);
    const onTouchCancel = (event: TouchEvent) => endTouch(event, true);

    popupNode.addEventListener("touchstart", onTouchStart, { passive: true });
    popupNode.addEventListener("touchmove", onTouchMove, { passive: false });
    popupNode.addEventListener("touchend", onTouchEnd);
    popupNode.addEventListener("touchcancel", onTouchCancel);
    return () => {
      popupNode.removeEventListener("touchstart", onTouchStart);
      popupNode.removeEventListener("touchmove", onTouchMove);
      popupNode.removeEventListener("touchend", onTouchEnd);
      popupNode.removeEventListener("touchcancel", onTouchCancel);
      if (touching?.owner === "sheet") {
        draggingRef.current = false;
        setDragging(false);
      }
    };
  }, [popupNode, resetDrag]);

  const onHandlePointerDown = (event: React.PointerEvent<HTMLDivElement>) => {
    if (!canDrag || closingRef.current) return;
    event.currentTarget.setPointerCapture(event.pointerId);
    dragRef.current = {
      pointerId: event.pointerId,
      startY: event.clientY,
    };
    draggingRef.current = true;
    setDragging(true);
  };

  const onHandlePointerMove = (event: React.PointerEvent<HTMLDivElement>) => {
    if (!draggingRef.current || dragRef.current.pointerId !== event.pointerId) {
      return;
    }

    moveDrag(event.clientY - dragRef.current.startY);
  };

  const onHandlePointerUp = (event: React.PointerEvent<HTMLDivElement>) => {
    if (!draggingRef.current || dragRef.current.pointerId !== event.pointerId) {
      return;
    }
    event.currentTarget.releasePointerCapture(event.pointerId);
    draggingRef.current = false;
    setDragging(false);

    finishDrag(event.clientY - dragRef.current.startY);
  };

  const onHandlePointerCancel = (event: React.PointerEvent<HTMLDivElement>) => {
    if (!draggingRef.current || dragRef.current.pointerId !== event.pointerId) {
      return;
    }
    event.currentTarget.releasePointerCapture(event.pointerId);
    draggingRef.current = false;
    setDragging(false);
    resetDrag();
  };

  const onOutsidePointerDown = (event: React.PointerEvent) => {
    if (!dismissOnOutsideClick || closingRef.current) return;
    outsidePointerRef.current = {
      pointerId: event.pointerId,
      moved: false,
      startX: event.clientX,
      startY: event.clientY,
    };
  };

  const onOutsidePointerMove = (event: React.PointerEvent) => {
    const state = outsidePointerRef.current;
    if (state.pointerId !== event.pointerId) return;
    const dx = event.clientX - state.startX;
    const dy = event.clientY - state.startY;
    if (dx * dx + dy * dy > 64) {
      state.moved = true;
    }
  };

  const onOutsidePointerUp = (event: React.PointerEvent) => {
    const state = outsidePointerRef.current;
    if (state.pointerId !== event.pointerId) return;
    if (!state.moved) dismiss(0);
    outsidePointerRef.current = {
      pointerId: -1,
      moved: false,
      startX: 0,
      startY: 0,
    };
  };

  if (!rendered) return null;

  const snapPoint = snapPoints[snapIndex]!;
  const isFull = snapPoint.fraction === 1 && snapPoint.maxPx === undefined;
  const height =
    dragHeightPx != null
      ? `${dragHeightPx}px`
      : bottomSheetSnapCssHeight(snapPoint);
  const sheetY = enterPhase === "onscreen" ? `${Math.max(0, dragY)}px` : "100%";
  const isEntering = enterPhase === "offscreen";

  return (
    <BottomSheetDismissContext.Provider value={dismiss}>
      <Sheet
        open={sheetOpen}
        modal={modal}
        disablePointerDismissal
        onOpenChange={(nextOpen) => {
          if (!nextOpen) dismiss(dragYRef.current);
        }}
      >
        <SheetPortal>
          {overlay === "none" ? (
            <SheetPrimitive.Backdrop
              data-slot="bottom-sheet-scrim"
              className={styles.scrimNone}
            />
          ) : (
            <SheetOverlay
              className={styles.overlayDefault}
              onPointerDown={onOutsidePointerDown}
              onPointerMove={onOutsidePointerMove}
              onPointerUp={onOutsidePointerUp}
              onPointerCancel={onOutsidePointerUp}
            />
          )}
          <SheetPrimitive.Popup
            ref={setPopupRef}
            data-slot="bottom-sheet"
            data-side="bottom"
            data-snap={snapIndex}
            className={cn(
              styles.sheet,
              isFull && styles.sheetFull,
              dragging && styles.sheetDragging,
              isEntering && styles.sheetEntering,
              className,
            )}
            style={
              {
                "--sheet-height": height,
                "--sheet-y": sheetY,
              } as React.CSSProperties
            }
            onTransitionEnd={(event) => {
              if (
                event.propertyName !== "transform" ||
                !closingRef.current ||
                event.target !== event.currentTarget
              ) {
                return;
              }
              const targetY = dragYRef.current;
              if (targetY <= 0) return;
              clearCloseTimer();
              finishClose();
            }}
          >
            <div
              ref={handleAreaRef}
              className={styles.handleArea}
              onPointerDown={onHandlePointerDown}
              onPointerMove={onHandlePointerMove}
              onPointerUp={onHandlePointerUp}
              onPointerCancel={onHandlePointerCancel}
            >
              <div className={styles.handle} aria-hidden />
            </div>
            <SheetTitle className={styles.titleHidden}>{title}</SheetTitle>
            <div
              className={cn(
                styles.body,
                containBody && styles.bodyContain,
                bodyClassName,
              )}
            >
              {children}
            </div>
          </SheetPrimitive.Popup>
        </SheetPortal>
      </Sheet>
    </BottomSheetDismissContext.Provider>
  );
}
