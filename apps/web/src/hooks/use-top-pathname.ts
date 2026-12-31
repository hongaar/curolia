import { createContext, useContext } from "react";
import { useLocation } from "react-router-dom";

/**
 * The path the person is really on. On phones a covered screen stays mounted under the one
 * on top, and there `useLocation()` keeps returning the covered screen's own path.
 */
export const TopPathnameContext = createContext<string | null>(null);

/** Whether this route is the screen on top, not one kept mounted underneath. */
export function useIsTopScreen(): boolean {
  const top = useContext(TopPathnameContext);
  const { pathname } = useLocation();
  return top === null || top === pathname;
}
