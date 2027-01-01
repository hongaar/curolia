import { useLayoutEffect, useRef } from "react";

import { masonryPositions } from "./masonry-layout";

/**
 * Positions the children of a grid with `masonryPositions`. The number of
 * columns is read from `--masonry-columns`, so breakpoints stay in CSS.
 *
 * All cards share one grid cell and are pushed down with a top margin, which
 * makes the grid as tall as its longest column without setting a height. The
 * styles are written directly, so a resize does not render React again.
 */
export function useMasonryLayout() {
  const gridRef = useRef<HTMLDivElement>(null);

  useLayoutEffect(() => {
    const grid = gridRef.current;
    if (!grid) return;

    const layout = () => {
      // Hidden: the cards report their size again once they are shown.
      if (grid.offsetWidth === 0) return;
      const items = Array.from(grid.children) as HTMLElement[];
      if (items.length === 0) return;

      const columnCount = Number(
        getComputedStyle(grid).getPropertyValue("--masonry-columns"),
      );
      const heights = items.map(
        (item) =>
          item.offsetHeight + parseFloat(getComputedStyle(item).marginBottom),
      );
      const positions = masonryPositions(
        heights,
        columnCount,
        items[0]!.offsetWidth,
      );
      items.forEach((item, index) => {
        const { column, top } = positions[index]!;
        item.style.setProperty("--masonry-column", String(column));
        item.style.marginTop = `${top}px`;
      });
    };

    // Only the cards are observed: their width follows the grid's, while the
    // grid's own height changes with every layout.
    const resizeObserver = new ResizeObserver(layout);
    const observeItems = () => {
      resizeObserver.disconnect();
      for (const item of grid.children) resizeObserver.observe(item);
    };
    const childObserver = new MutationObserver(() => {
      observeItems();
      layout();
    });

    grid.dataset.placed = "true";
    layout();
    observeItems();
    childObserver.observe(grid, { childList: true });

    return () => {
      childObserver.disconnect();
      resizeObserver.disconnect();
    };
  }, []);

  return gridRef;
}
