import { useNativeScreen } from "@/hooks/use-native-screen";
import { featureFlags } from "@/lib/feature-flags";
import { hasNativeScreens } from "@/lib/native-screen";
import { mayHaveSession } from "@/lib/stored-session";
import { useAuth } from "@/providers/auth-provider";
import { LazySignedInRoot } from "@/routes/lazy-app-area";
import { Capacitor } from "@capacitor/core";
import { LandingPage, NativeAppLandingPage } from "@curolia/site/pages";
import { CuroliaLoadingSplash } from "@curolia/ui/loading-splash";
import { useState } from "react";

/** `/` — marketing landing for guests; active map redirect for signed-in users. */
export function RootPage() {
  const { user, loading } = useAuth();
  const [waitForSession] = useState(mayHaveSession);
  const guest = !user && !(loading && waitForSession);

  // The Android app draws the welcome itself; its buttons lead to the sign in routes.
  useNativeScreen("welcome", {
    enabled: featureFlags.nativeSignIn && hasNativeScreens() && guest,
  });

  if (user) return <LazySignedInRoot />;

  // Guests keep the server-rendered landing page instead of seeing it replaced
  // by a loading screen while the (absent) session is looked up.
  if (loading && waitForSession) {
    return <CuroliaLoadingSplash fill statusLabel="Loading" />;
  }

  if (Capacitor.isNativePlatform()) {
    return <NativeAppLandingPage />;
  }

  return <LandingPage />;
}
