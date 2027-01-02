import {
  flip,
  offset,
  shift,
  size,
  type Middleware,
  type Padding,
} from "@floating-ui/dom";

/** Space from map anchor (marker center) to panel — matches new-pin floating form. */
export const MAP_ANCHOR_PANEL_GAP_PX = 14;

/** Collision picker sits beside markers up to `lg` photo size (~3.25rem). */
export const MAP_COLLISION_PANEL_GAP_PX = 30;

const VIEWPORT_EDGE_PX = 12;

function readRootCssLength(varName: string, fallback = 0): number {
  if (typeof document === "undefined") return fallback;
  const probe = document.createElement("div");
  probe.style.position = "fixed";
  probe.style.visibility = "hidden";
  probe.style.pointerEvents = "none";
  probe.style.top = "0";
  probe.style.left = "0";
  probe.style.width = "0";
  probe.style.height = `var(${varName}, 0px)`;
  document.documentElement.appendChild(probe);
  const value = probe.getBoundingClientRect().height;
  probe.remove();
  return value || fallback;
}

function readLayerCssLength(layer: Element, varName: string): number {
  const probe = document.createElement("div");
  probe.style.position = "absolute";
  probe.style.visibility = "hidden";
  probe.style.pointerEvents = "none";
  probe.style.top = "0";
  probe.style.left = "0";
  probe.style.width = `var(${varName}, 0px)`;
  layer.appendChild(probe);
  const value = probe.getBoundingClientRect().width;
  layer.removeChild(probe);
  return value;
}

/** Keep map-anchored panels inside the visible map (below toolbar, clear of side sheet). */
export function mapFloatingViewportPadding(): Padding {
  if (typeof window === "undefined") return VIEWPORT_EDGE_PX;

  const layer = document.querySelector("[data-curolia-map-layer]");
  if (layer) {
    const rect = layer.getBoundingClientRect();
    const panelRight = readLayerCssLength(layer, "--map-panel-right");
    const visibleRight = rect.right - panelRight;

    return {
      top: rect.top + VIEWPORT_EDGE_PX,
      right: Math.max(
        VIEWPORT_EDGE_PX,
        window.innerWidth - visibleRight + VIEWPORT_EDGE_PX,
      ),
      bottom: Math.max(
        VIEWPORT_EDGE_PX,
        window.innerHeight - rect.bottom + VIEWPORT_EDGE_PX,
      ),
      left: rect.left + VIEWPORT_EDGE_PX,
    };
  }

  const toolbarOffset = readRootCssLength("--toolbar-offset");
  return {
    top: toolbarOffset + VIEWPORT_EDGE_PX,
    right: readRootCssLength("--safe-right") + VIEWPORT_EDGE_PX,
    bottom: readRootCssLength("--safe-bottom") + VIEWPORT_EDGE_PX,
    left: readRootCssLength("--safe-left") + VIEWPORT_EDGE_PX,
  };
}

function normalizePadding(padding: Padding): {
  top: number;
  right: number;
  bottom: number;
  left: number;
} {
  if (typeof padding === "number") {
    return {
      top: padding,
      right: padding,
      bottom: padding,
      left: padding,
    };
  }
  return {
    top: padding.top ?? 0,
    right: padding.right ?? 0,
    bottom: padding.bottom ?? 0,
    left: padding.left ?? 0,
  };
}

/** Bottom view switcher on phones: its offset, height and some air above it. */
const PHONE_BOTTOM_NAV_REM = 0.75 + 2.75 + 0.5;

/** Screen height below the map, taken by the timeline when it is expanded. */
export function heightBelowMapLayer(): number {
  if (typeof document === "undefined") return 0;
  const layer = document.querySelector("[data-curolia-map-layer]");
  if (!layer) return 0;
  return Math.max(0, window.innerHeight - layer.getBoundingClientRect().bottom);
}

/**
 * How much of the map the app's floating menus cover, in pixels. Only phones
 * draw the map underneath them; elsewhere the map starts below the toolbar.
 */
export function mapChromeInset(): { top: number; bottom: number } {
  const none = { top: 0, bottom: 0 };
  if (typeof document === "undefined") return none;
  const layer = document.querySelector("[data-curolia-map-layer]");
  if (!layer || layer.getBoundingClientRect().top > 0) return none;
  // The timeline's handle sits on the map, above the view switcher.
  const handle = layer.querySelector("[data-map-timeline-handle]");
  const handleInset = handle
    ? layer.getBoundingClientRect().bottom - handle.getBoundingClientRect().top
    : 0;
  const remPx = parseFloat(getComputedStyle(document.documentElement).fontSize);
  return {
    top: readRootCssLength("--toolbar-offset"),
    bottom: Math.max(
      handleInset,
      readRootCssLength("--safe-bottom") +
        PHONE_BOTTOM_NAV_REM * remPx -
        heightBelowMapLayer(),
    ),
  };
}

/** Map fly/fit padding that keeps a point clear of a screen-rect (e.g. floating dialog). */
export function mapPaddingAvoidRect(rect: DOMRect | null): {
  top: number;
  right: number;
  bottom: number;
  left: number;
} {
  const base = normalizePadding(mapFloatingViewportPadding());
  if (!rect || typeof window === "undefined") return base;

  const edge = 16;
  return {
    top: Math.max(base.top, edge),
    left: Math.max(base.left, edge),
    right: Math.max(base.right, window.innerWidth - rect.left + edge),
    bottom: Math.max(base.bottom, window.innerHeight - rect.top + edge),
  };
}

/** Floating UI middleware for anchored map panels (new pin dialog, marker hover). */
export function mapAnchorPanelMiddleware(
  gapPx: number = MAP_ANCHOR_PANEL_GAP_PX,
): Middleware[] {
  const padding = mapFloatingViewportPadding();

  return [
    offset(gapPx),
    flip({
      fallbackPlacements: ["left", "top", "bottom"],
      padding,
    }),
    shift({ padding, crossAxis: true }),
    size({
      padding,
      apply({ availableHeight, availableWidth, elements }) {
        const maxH = Math.max(140, availableHeight);
        const maxW = Math.min(400, Math.max(288, availableWidth));
        Object.assign(elements.floating.style, {
          maxHeight: `${maxH}px`,
          maxWidth: `${maxW}px`,
        });
      },
    }),
  ];
}
