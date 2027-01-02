import { UnsavedEditsPrompt } from "@/components/unsaved-edits/unsaved-edits-prompt";
import { addUnsavedForm } from "@/lib/unsaved-edits";
import {
  useCallback,
  useLayoutEffect,
  useRef,
  useState,
  type ReactNode,
} from "react";

/**
 * Warns before the edits of a form are lost: when the person goes to another
 * page or closes the tab, and when the form closes itself through `leave`.
 * Render `prompt` inside the form's own `Dialog`, so that it opens over it.
 */
export function useUnsavedEdits(dirty: boolean): {
  /** Runs `close` at once, or after the person gave up their edits. */
  leave: (close: () => void) => void;
  /** Call once the edits are saved or the pin is gone, before going elsewhere. */
  release: () => void;
  prompt: ReactNode;
} {
  const [pending, setPending] = useState<{ leave: () => void } | null>(null);
  const unregisterRef = useRef<(() => void) | null>(null);

  const ask = useCallback(
    (leave: () => void) => setPending({ leave }),
    [setPending],
  );

  const release = useCallback(() => {
    unregisterRef.current?.();
    unregisterRef.current = null;
  }, []);

  useLayoutEffect(() => {
    if (!dirty) return;
    unregisterRef.current = addUnsavedForm(ask);
    return release;
  }, [dirty, ask, release]);

  const leave = useCallback(
    (close: () => void) => {
      if (unregisterRef.current) ask(close);
      else close();
    },
    [ask],
  );

  return {
    leave,
    release,
    prompt: (
      <UnsavedEditsPrompt
        open={pending !== null}
        onKeep={() => setPending(null)}
        onDiscard={() => {
          setPending(null);
          release();
          pending?.leave();
        }}
      />
    ),
  };
}
