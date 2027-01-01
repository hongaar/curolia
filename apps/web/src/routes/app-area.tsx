// First, so component styles load in the order of the `@curolia/ui` index and
// not in the order in which the screens below happen to use them.
import "@curolia/ui";

import {
  AppShell,
  AppShellFrame,
  SignedInAppProviders,
} from "@/components/layout/app-shell";
import { useNativeTheme } from "@/hooks/use-native-theme";
// Before any screen shows an image: says how images are resized.
import "@/lib/image-storage";
import { whenIdle } from "@/lib/preload-app-area";
import { RootMapRedirect } from "@/components/root/root-map-redirect";
import { ExploreProvider } from "@/providers/explore-provider";
import { GlobalSearchPlaceProvider } from "@/providers/global-search-place-provider";
import { MapProvider } from "@/providers/map-provider";
import { appShellRouteElements } from "@/routes/app-shell-routes";
import { ProtectedLayout } from "@/routes/protected-layout";
import { StackLayout } from "@/routes/stack-layout";
import { preloadMarkdownContent } from "@curolia/ui/markdown-content";
import { useEffect } from "react";
import { Route, Routes } from "react-router-dom";

/**
 * Everything behind the app shell (maps, pins, profiles, settings).
 * Load it through `lazy-app-area.tsx` only, so marketing and login pages do not
 * download the map code.
 */
export function AppArea() {
  // Pin and blog texts need it; fetching it early avoids a gap on first open.
  useEffect(() => whenIdle(preloadMarkdownContent), []);
  useNativeTheme();

  return (
    <Routes>
      <Route element={<ProtectedLayout />}>
        <Route element={<AppShell />}>
          <Route path="/*" element={<StackLayout />}>
            {appShellRouteElements}
          </Route>
        </Route>
      </Route>
    </Routes>
  );
}

/** Signed-in `/`: opens the active map inside the app shell. */
export function SignedInRoot() {
  useNativeTheme();
  return (
    <MapProvider>
      <ExploreProvider>
        <GlobalSearchPlaceProvider>
          <SignedInAppProviders>
            <AppShellFrame>
              <RootMapRedirect />
            </AppShellFrame>
          </SignedInAppProviders>
        </GlobalSearchPlaceProvider>
      </ExploreProvider>
    </MapProvider>
  );
}
