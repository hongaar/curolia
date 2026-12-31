import type * as React from "react";
import { useEffect, useRef, useState } from "react";

/** Distance from a scroll container's edge where dragging starts to scroll it. */
const SCROLL_EDGE_PX = 48;
const SCROLL_STEP_PX = 10;

function scrollParent(el: HTMLElement): HTMLElement {
  for (let node = el.parentElement; node; node = node.parentElement) {
    const { overflowY } = getComputedStyle(node);
    if (
      (overflowY === "auto" || overflowY === "scroll") &&
      node.scrollHeight > node.clientHeight
    ) {
      return node;
    }
  }
  return document.documentElement;
}

type Drag = {
  pointerId: number;
  from: number;
  over: number | null;
  item: HTMLElement;
  scroller: HTMLElement;
  startX: number;
  startY: number;
  startScroll: number;
  x: number;
  y: number;
  frame: number;
};

/**
 * Drag-to-reorder with pointer events, so it works with a mouse, a pen, and by
 * touch (HTML drag and drop does not start from a touch in mobile browsers).
 */
export function usePhotoGridDrag(
  itemCount: number,
  onMove: (from: number, to: number) => void,
) {
  const gridRef = useRef<HTMLDivElement>(null);
  const dragRef = useRef<Drag | null>(null);
  const [dragIndex, setDragIndex] = useState<number | null>(null);
  const [overIndex, setOverIndex] = useState<number | null>(null);

  /** Moves the lifted item under the pointer and finds the item below it. */
  function track(drag: Drag) {
    const dx = drag.x - drag.startX;
    const dy =
      drag.y - drag.startY + (drag.scroller.scrollTop - drag.startScroll);
    drag.item.style.transform = `translate(${dx}px, ${dy}px)`;

    const over = Array.from(gridRef.current?.children ?? []).findIndex(
      (el, index) => {
        if (index === drag.from || index >= itemCount) return false;
        const r = el.getBoundingClientRect();
        return (
          drag.x >= r.left &&
          drag.x <= r.right &&
          drag.y >= r.top &&
          drag.y <= r.bottom
        );
      },
    );
    drag.over = over === -1 ? null : over;
    setOverIndex(drag.over);
  }

  function scrollNearEdge() {
    const drag = dragRef.current;
    if (!drag) return;
    const isPage = drag.scroller === document.documentElement;
    const rect = drag.scroller.getBoundingClientRect();
    const top = isPage ? 0 : rect.top;
    const bottom = isPage ? window.innerHeight : rect.bottom;
    const before = drag.scroller.scrollTop;
    if (drag.y < top + SCROLL_EDGE_PX) {
      drag.scroller.scrollTop -= SCROLL_STEP_PX;
    } else if (drag.y > bottom - SCROLL_EDGE_PX) {
      drag.scroller.scrollTop += SCROLL_STEP_PX;
    }
    if (drag.scroller.scrollTop !== before) track(drag);
    drag.frame = requestAnimationFrame(scrollNearEdge);
  }

  function finish(commit: boolean) {
    const drag = dragRef.current;
    if (!drag) return;
    dragRef.current = null;
    cancelAnimationFrame(drag.frame);
    drag.item.style.transform = "";
    setDragIndex(null);
    setOverIndex(null);
    if (commit && drag.over !== null) onMove(drag.from, drag.over);
  }

  useEffect(
    () => () => {
      if (dragRef.current) cancelAnimationFrame(dragRef.current.frame);
      dragRef.current = null;
    },
    [],
  );

  function handleProps(
    index: number,
  ): Pick<
    React.ComponentProps<"button">,
    | "onPointerDown"
    | "onPointerMove"
    | "onPointerUp"
    | "onPointerCancel"
    | "onLostPointerCapture"
  > {
    const isActive = (e: React.PointerEvent) =>
      dragRef.current?.pointerId === e.pointerId;
    return {
      onPointerDown: (e) => {
        const item = gridRef.current?.children[index];
        if (e.button !== 0 || dragRef.current) return;
        if (!(item instanceof HTMLElement)) return;
        e.currentTarget.setPointerCapture(e.pointerId);
        const scroller = scrollParent(item);
        dragRef.current = {
          pointerId: e.pointerId,
          from: index,
          over: null,
          item,
          scroller,
          startX: e.clientX,
          startY: e.clientY,
          startScroll: scroller.scrollTop,
          x: e.clientX,
          y: e.clientY,
          frame: requestAnimationFrame(scrollNearEdge),
        };
        setDragIndex(index);
      },
      onPointerMove: (e) => {
        const drag = dragRef.current;
        if (!drag || !isActive(e)) return;
        drag.x = e.clientX;
        drag.y = e.clientY;
        track(drag);
      },
      onPointerUp: (e) => {
        if (isActive(e)) finish(true);
      },
      onPointerCancel: (e) => {
        if (isActive(e)) finish(false);
      },
      onLostPointerCapture: (e) => {
        if (isActive(e)) finish(false);
      },
    };
  }

  return { gridRef, dragIndex, overIndex, handleProps };
}
