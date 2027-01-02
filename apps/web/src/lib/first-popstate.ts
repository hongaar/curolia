type Listener = (event: PopStateEvent) => void;

let listener: Listener | null = null;

/**
 * Lets one listener hear the browser's back and forward buttons before the
 * router does. Chromium calls the window's popstate listeners in the order they
 * were added, also those with `capture`, so this has to run before the router
 * starts. `main.tsx` calls it.
 */
export function installFirstPopState() {
  window.addEventListener("popstate", (event) => listener?.(event));
}

/** Sets the listener. Returns a function that takes it out again. */
export function onFirstPopState(next: Listener): () => void {
  listener = next;
  return () => {
    if (listener === next) listener = null;
  };
}
