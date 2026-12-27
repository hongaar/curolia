import { useCallback, useLayoutEffect, useRef } from "react";
import {
  createSearchParams,
  useLocation,
  useNavigate,
  useSearchParams,
  type NavigateOptions,
  type URLSearchParamsInit,
} from "react-router-dom";

export function locationWithPreservedHash(
  pathname: string,
  searchParams: URLSearchParams,
  hash: string,
): { pathname: string; search: string; hash: string } {
  const q = searchParams.toString();
  return {
    pathname,
    search: q ? `?${q}` : "",
    hash,
  };
}

/**
 * Like `useSearchParams`, but `setSearchParams` keeps the current hash.
 * React Router's setter navigates to `"?" + params`, which drops the fragment.
 *
 * Functional updates receive the latest params, not those of the render that
 * created the setter, so a delayed update (camera idle sync) cannot undo a
 * newer one (selecting a pin).
 */
export function useSearchParamsPreservingHash() {
  const [searchParams] = useSearchParams();
  const location = useLocation();
  const navigate = useNavigate();
  const pathnameRef = useRef(location.pathname);
  const hashRef = useRef(location.hash);
  const searchParamsRef = useRef(searchParams);
  useLayoutEffect(() => {
    pathnameRef.current = location.pathname;
    hashRef.current = location.hash;
    searchParamsRef.current = searchParams;
  }, [location, searchParams]);

  const setSearchParams = useCallback(
    (
      nextInit?:
        URLSearchParamsInit | ((prev: URLSearchParams) => URLSearchParamsInit),
      navigateOpts?: NavigateOptions,
    ) => {
      const next = createSearchParams(
        typeof nextInit === "function"
          ? nextInit(new URLSearchParams(searchParamsRef.current))
          : nextInit,
      );
      // Navigation commits asynchronously; let the next update build on this one.
      searchParamsRef.current = next;
      navigate(
        locationWithPreservedHash(pathnameRef.current, next, hashRef.current),
        navigateOpts,
      );
    },
    [navigate],
  );

  return [searchParams, setSearchParams] as const;
}
