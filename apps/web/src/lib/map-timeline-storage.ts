const STORAGE_KEY = "map:timelineExpanded";

/** Whether this browser last left the timeline below the map open; one choice for all maps. */
export function readTimelineExpanded(): boolean {
  try {
    return localStorage.getItem(STORAGE_KEY) === "true";
  } catch {
    return false;
  }
}

export function writeTimelineExpanded(expanded: boolean): void {
  try {
    localStorage.setItem(STORAGE_KEY, String(expanded));
  } catch {
    /* quota / private mode */
  }
}
