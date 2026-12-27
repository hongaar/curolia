const RELOADED_AT_KEY = "curolia:stale-chunk-reload";
const RELOAD_COOLDOWN_MS = 60_000;

/**
 * After a deploy, an open tab can ask for a code file that no longer exists.
 * Reload once to pick up the new version; if it fails again soon after (offline,
 * for example), let the error reach the error boundary instead of looping.
 */
export function shouldReloadForStaleChunk(
  storage: Pick<Storage, "getItem" | "setItem">,
  now: number,
): boolean {
  const last = Number(storage.getItem(RELOADED_AT_KEY) ?? 0);
  if (now - last < RELOAD_COOLDOWN_MS) return false;
  storage.setItem(RELOADED_AT_KEY, String(now));
  return true;
}
