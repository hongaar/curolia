import { useEffect, useState } from "react";
import { useLocation } from "react-router-dom";

/**
 * The one-time token of a link in an email (`#token=…`). It is used only when the person acts on
 * the page: mail scanners open links too, and would otherwise use it up. It sits in the fragment,
 * which browsers send to no server, and leaves the address bar at once, so that analytics and
 * error reports don't pick it up either.
 */
export function useEmailLinkToken(): string | null {
  const { hash } = useLocation();
  const [token] = useState(() =>
    new URLSearchParams(hash.slice(1)).get("token"),
  );

  useEffect(() => {
    if (!token) return;
    const { pathname, search } = window.location;
    window.history.replaceState(window.history.state, "", pathname + search);
  }, [token]);

  return token;
}
