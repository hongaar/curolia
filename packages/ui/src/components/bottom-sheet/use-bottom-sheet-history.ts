import { useEffect, useRef, type RefObject } from "react";

import { addHistoryOverlay } from "../../lib/history-overlays";
import {
  BOTTOM_SHEET_HISTORY_STATE,
  isBottomSheetHistoryState,
} from "./bottom-sheet-history";

/** Push a history entry while open so browser / hardware back closes the sheet. */
export function useBottomSheetHistory(
  open: boolean,
  dismiss: () => void,
  enabled = true,
  /** Set by programmatic `dismiss()` so cleanup can clear programmatic flag. */
  programmaticDismissRef?: RefObject<boolean>,
) {
  const dismissRef = useRef(dismiss);
  dismissRef.current = dismiss;

  useEffect(() => {
    if (!open || !enabled) return;

    const stateBeforePush = window.history.state;
    if (!isBottomSheetHistoryState(window.history.state)) {
      const mergedState =
        stateBeforePush &&
        typeof stateBeforePush === "object" &&
        !Array.isArray(stateBeforePush)
          ? { ...stateBeforePush, ...BOTTOM_SHEET_HISTORY_STATE }
          : BOTTOM_SHEET_HISTORY_STATE;
      window.history.pushState(mergedState, "");
    }
    let pushed = true;

    const removeOverlay = addHistoryOverlay(() => {
      pushed = false;
      dismissRef.current();
    });
    return () => {
      removeOverlay();
      if (pushed && isBottomSheetHistoryState(window.history.state)) {
        window.history.replaceState(stateBeforePush ?? {}, "");
      }
      if (programmaticDismissRef?.current) {
        programmaticDismissRef.current = false;
      }
    };
  }, [open, enabled, programmaticDismissRef]);
}

export { isBottomSheetHistoryState };
