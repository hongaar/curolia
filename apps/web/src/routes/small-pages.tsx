import { featureFlags } from "@/lib/feature-flags";
import { hasNativeScreens } from "@/lib/native-screen";
import { lazy, Suspense } from "react";
import { Outlet } from "react-router-dom";

const NativePageRoute = lazy(() => import("@/routes/native-page-route"));

/**
 * Around the routes of the small pages (texts, licenses, API docs), which the Android app draws
 * natively behind the flag `nativeSmallPages`. This is part of every page's first load, so what
 * only the Android app needs is loaded apart.
 */
export function SmallPages() {
  return featureFlags.nativeSmallPages && hasNativeScreens() ? (
    <Suspense>
      <NativePageRoute />
    </Suspense>
  ) : (
    <Outlet />
  );
}
