import { useCallback, useLayoutEffect, useRef } from "react";

/**
 * A callback whose identity never changes but always runs the latest `handler`.
 * Lets memoized list rows skip re-rendering. Call it from event handlers only.
 */
export function useStableCallback<Args extends unknown[]>(
  handler: ((...args: Args) => void) | undefined,
): (...args: Args) => void {
  const handlerRef = useRef(handler);
  useLayoutEffect(() => {
    handlerRef.current = handler;
  });
  return useCallback((...args: Args) => handlerRef.current?.(...args), []);
}
