import {
  getRegisteredPageTitle,
  staticPageTitle,
  subscribePageTitles,
} from "@/lib/page-title";
import { SITE_NAME } from "@/ssr/seo";
import { useLayoutEffect, useRef, useSyncExternalStore } from "react";
import { useLocation } from "react-router-dom";

/** Keeps the browser title in sync with the current screen. */
export function DocumentTitle() {
  const { pathname } = useLocation();
  const initialPathnameRef = useRef<string | null>(pathname);
  const registeredTitle = useSyncExternalStore(
    subscribePageTitles,
    () => getRegisteredPageTitle(pathname),
    () => null,
  );
  const title = registeredTitle ?? staticPageTitle(pathname);

  useLayoutEffect(() => {
    if (pathname !== initialPathnameRef.current) {
      initialPathnameRef.current = null;
    }
    if (title) {
      document.title = title;
    } else if (initialPathnameRef.current === null) {
      document.title = SITE_NAME;
    }
    // Otherwise keep the server-rendered title until the screen's data loads.
  }, [pathname, title]);

  return null;
}
