import { useEffect, useSyncExternalStore, type RefObject } from "react";

/**
 * Phone toolbar on blog/gallery: `top` shows everything, `collapsed` only the
 * logo, and `open` everything again over scrolled content.
 */
export type ToolbarScrollState = "top" | "collapsed" | "open";

/** Ignore tiny offsets such as sub-pixel scroll positions. */
const SCROLLED_PX = 8;
/** Scrolling this far after opening the toolbar collapses it again. */
const RECOLLAPSE_PX = 48;

let state: ToolbarScrollState = "top";
let scrollTop = 0;
let openedAt = 0;
const listeners = new Set<() => void>();

function setState(next: ToolbarScrollState) {
  if (next === state) return;
  state = next;
  for (const listener of listeners) listener();
}

function onScrollTop(next: number) {
  scrollTop = next;
  if (next <= SCROLLED_PX) setState("top");
  else if (state === "top") setState("collapsed");
  else if (state === "open" && Math.abs(next - openedAt) > RECOLLAPSE_PX)
    setState("collapsed");
}

export function openCollapsedToolbar() {
  if (state !== "collapsed") return;
  openedAt = scrollTop;
  setState("open");
}

/** Collapses the toolbar while `scrollRef` is scrolled; resets on unmount. */
export function usePublishToolbarScroll(
  scrollRef: RefObject<HTMLElement | null>,
  enabled = true,
) {
  useEffect(() => {
    const el = scrollRef.current;
    if (!enabled || !el) return;
    const onScroll = () => onScrollTop(el.scrollTop);
    onScroll();
    el.addEventListener("scroll", onScroll, { passive: true });
    return () => {
      el.removeEventListener("scroll", onScroll);
      onScrollTop(0);
    };
  }, [scrollRef, enabled]);
}

export function useToolbarScrollState(): ToolbarScrollState {
  return useSyncExternalStore(
    (onChange) => {
      listeners.add(onChange);
      return () => listeners.delete(onChange);
    },
    () => state,
    () => "top",
  );
}
