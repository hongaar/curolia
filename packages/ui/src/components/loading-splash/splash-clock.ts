/**
 * While the app opens, one splash follows another: for the session, for the code, for the maps.
 * To the person that is one wait, so they share one clock: the next splash goes on where the
 * last one stopped, instead of taking the logo away and bringing it back.
 */

/** A splash this soon after the last one belongs to the same wait. */
const SAME_WAIT_MS = 500;

let startedAt = 0;
let shown = 0;
let goneAt = Number.NEGATIVE_INFINITY;

/** How long the person has been waiting: 0 for a splash that starts a new wait. */
export function splashAge(now = performance.now()): number {
  return shown > 0 || now - goneAt < SAME_WAIT_MS ? now - startedAt : 0;
}

/** Counts a splash as shown, until the function it returns is called. */
export function startSplash(now = performance.now()): () => void {
  if (splashAge(now) === 0) startedAt = now;
  shown += 1;
  return () => {
    shown -= 1;
    goneAt = performance.now();
  };
}

/** Whether a splash is on screen now. */
export function isLoadingSplashShown(): boolean {
  return shown > 0;
}
