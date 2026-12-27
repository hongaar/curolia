/** Run `task` when the browser has nothing more urgent to do. */
export function whenIdle(task: () => void): () => void {
  if (typeof window.requestIdleCallback === "function") {
    const handle = window.requestIdleCallback(task, { timeout: 2_000 });
    return () => window.cancelIdleCallback(handle);
  }
  const handle = window.setTimeout(task, 500);
  return () => window.clearTimeout(handle);
}

/**
 * Fetch the app code while the visitor is still on a page that leads into it
 * (such as login), so the map opens without waiting for the download.
 * A failed preload is ignored: opening the app area requests it again.
 */
export function preloadAppAreaWhenIdle(): () => void {
  return whenIdle(() => {
    void import("@/routes/app-area").catch(() => undefined);
  });
}
