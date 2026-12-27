/**
 * Overlays that pushed a history entry, lowest first. Going back closes only
 * the top one. This is tracked here rather than read from `history.state`,
 * because the router drops our markers whenever it replaces the URL.
 */
const overlays: { onBack: () => void }[] = [];

function onPopState() {
  overlays.at(-1)?.onBack();
}

/** Returns a function that removes the overlay again. */
export function addHistoryOverlay(onBack: () => void): () => void {
  const overlay = { onBack };
  if (overlays.length === 0) window.addEventListener("popstate", onPopState);
  overlays.push(overlay);
  return () => {
    overlays.splice(overlays.indexOf(overlay), 1);
    if (overlays.length === 0) {
      window.removeEventListener("popstate", onPopState);
    }
  };
}

/** Whether going back in history would close an overlay instead of the page. */
export function hasHistoryOverlay(): boolean {
  return overlays.length > 0;
}
