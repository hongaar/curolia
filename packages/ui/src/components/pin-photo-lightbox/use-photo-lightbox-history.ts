import { useCallback, useEffect, useRef } from "react";

import { addHistoryOverlay } from "../../lib/history-overlays";

const HISTORY_KEY = "photoLightbox";

function isLightboxHistoryState(state: unknown): boolean {
  return (
    typeof state === "object" &&
    state !== null &&
    (state as Record<string, unknown>)[HISTORY_KEY] === true
  );
}

/**
 * Push a history entry while the lightbox is open, so going back closes the
 * photo and keeps the page (or bottom sheet) it was opened from. Returns the
 * function that closes the lightbox from its own controls.
 */
export function usePhotoLightboxHistory(
  open: boolean,
  onClose: () => void,
): () => void {
  const onCloseRef = useRef(onClose);
  onCloseRef.current = onClose;
  const hasEntryRef = useRef(false);

  useEffect(() => {
    if (!open) return;

    const stateBeforePush: unknown = window.history.state;
    window.history.pushState(
      { ...(stateBeforePush as object | null), [HISTORY_KEY]: true },
      "",
    );

    hasEntryRef.current = true;
    const removeOverlay = addHistoryOverlay(() => {
      hasEntryRef.current = false;
      onCloseRef.current();
    });
    return () => {
      removeOverlay();
      hasEntryRef.current = false;
      // Unmounted without going back: leave no lightbox entry behind.
      if (isLightboxHistoryState(window.history.state)) {
        window.history.replaceState(stateBeforePush, "");
      }
    };
  }, [open]);

  return useCallback(() => {
    if (hasEntryRef.current) window.history.back();
    else onCloseRef.current();
  }, []);
}
