import { onFirstPopState } from "@/lib/first-popstate";
import { currentHistoryIndex } from "@/lib/history-index";
import { hasUnsavedEdits, leaveUnsavedEdits } from "@/lib/unsaved-edits";
import {
  useContext,
  useEffect,
  useMemo,
  useRef,
  type ContextType,
  type ReactNode,
} from "react";
import {
  parsePath,
  UNSAFE_NavigationContext as NavigationContext,
  useLocation,
} from "react-router-dom";

type Navigator = ContextType<typeof NavigationContext>["navigator"];

/** Whether an address is another page. A change of only the map's position or filter is not. */
function isOtherPage(to: Parameters<Navigator["push"]>[0]): boolean {
  const { pathname } = typeof to === "string" ? parsePath(to) : to;
  return Boolean(pathname) && pathname !== window.location.pathname;
}

/**
 * Has links, `navigate()` and the browser's back and forward buttons ask before
 * they leave a form with unsaved edits. React Router's own `useBlocker` needs
 * its data router, which would add to the first load of every page.
 */
export function UnsavedEditsNavigation({ children }: { children: ReactNode }) {
  const context = useContext(NavigationContext);
  const location = useLocation();
  /** Where the page on screen is in the history. */
  const indexRef = useRef<number | null>(null);

  useEffect(() => {
    indexRef.current = currentHistoryIndex();
  }, [location]);

  useEffect(() => {
    /** What to ask once the browser is back where it was. */
    let whenReturned: (() => void) | null = null;

    // The browser has already moved when it says so. This goes back to the page
    // on screen first, before the router or an open sheet hears of it.
    const onPopState = (event: PopStateEvent) => {
      if (whenReturned) {
        event.stopImmediatePropagation();
        const ask = whenReturned;
        whenReturned = null;
        ask();
        return;
      }
      if (!hasUnsavedEdits()) return;
      const from = indexRef.current;
      const to = currentHistoryIndex();
      // An open photo has an entry of its own with the index of its page.
      if (from === null || to === null || from === to) return;
      event.stopImmediatePropagation();
      const delta = to - from;
      whenReturned = () => leaveUnsavedEdits(() => window.history.go(delta));
      window.history.go(-delta);
    };
    return onFirstPopState(onPopState);
  }, []);

  const guarded = useMemo(() => {
    const { navigator } = context;
    const guardedNavigator = Object.create(navigator) as Navigator;
    guardedNavigator.push = (to, ...rest) => {
      if (isOtherPage(to)) leaveUnsavedEdits(() => navigator.push(to, ...rest));
      else navigator.push(to, ...rest);
    };
    guardedNavigator.replace = (to, ...rest) => {
      if (isOtherPage(to)) {
        leaveUnsavedEdits(() => navigator.replace(to, ...rest));
      } else navigator.replace(to, ...rest);
    };
    return { ...context, navigator: guardedNavigator };
  }, [context]);

  return (
    <NavigationContext.Provider value={guarded}>
      {children}
    </NavigationContext.Provider>
  );
}
