import { useEffect, useSyncExternalStore } from "react";

/** Map, blog and gallery pages publish their quick-settings opener so the map picker list can host it (mobile). */
export type MapQuickSettingsSlot = { open: () => void };

let current: MapQuickSettingsSlot | null = null;
const listeners = new Set<() => void>();

function setMapQuickSettingsSlot(slot: MapQuickSettingsSlot | null) {
  current = slot;
  for (const listener of listeners) listener();
}

/** Publishes the opener while mounted; pass null when the viewer may not edit settings. */
export function usePublishMapQuickSettings(open: (() => void) | null) {
  useEffect(() => {
    setMapQuickSettingsSlot(open ? { open } : null);
    return () => setMapQuickSettingsSlot(null);
  }, [open]);
}

export function useMapQuickSettingsSlot(): MapQuickSettingsSlot | null {
  return useSyncExternalStore(
    (onChange) => {
      listeners.add(onChange);
      return () => listeners.delete(onChange);
    },
    () => current,
    () => null,
  );
}
