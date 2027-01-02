import { MainToolbar } from "@/components/layout/main-toolbar";
import { NotificationsRealtimeSync } from "@/components/layout/notifications-realtime-sync";
import { OnboardingTour } from "@/components/onboarding/onboarding-tour";
import { UnsavedEditsNavigation } from "@/components/unsaved-edits/unsaved-edits-navigation";
import { FrozenBaseLocationProvider } from "@/hooks/use-frozen-base-location";
import { useNativeBackButton } from "@/hooks/use-native-back-button";
import { useStackTransitions } from "@/hooks/use-stack-transitions";
import { reportAppError } from "@/lib/bugsink";
import { passwordSignInNoted } from "@/lib/passkey-offer";
import { passkeysAvailable } from "@/lib/passkeys";
import { isPublicProfileViewPathname } from "@/lib/profile-route";
import { isBaseRoute, isStackRoute } from "@/lib/stack-routes";
import { useAuth } from "@/providers/auth-provider";
import { ModerationProvider } from "@/providers/moderation-provider";
import { NavigationShellProvider } from "@/providers/navigation-shell-provider";
import { AppShellLayout } from "@curolia/ui/app-shell";
import { ErrorBoundary } from "@curolia/ui/error-boundary";
import { lazy, Suspense, type ReactNode } from "react";

import { Outlet, useLocation } from "react-router-dom";

// Shown once in a while after a password sign in, so it stays out of the first load.
const PasskeyOffer = lazy(() =>
  import("@/components/auth/passkey-offer").then((m) => ({
    default: m.PasskeyOffer,
  })),
);

export function AppShellFrame({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const { pathname } = useLocation();
  const stackTransitions = useStackTransitions();
  const showMainToolbar =
    !stackTransitions ||
    !isStackRoute(pathname) ||
    isPublicProfileViewPathname(pathname);

  useNativeBackButton();

  return (
    <AppShellLayout
      notifications={
        user ? <NotificationsRealtimeSync userId={user.id} /> : null
      }
      header={showMainToolbar ? <MainToolbar /> : undefined}
    >
      <ErrorBoundary
        fallbackLayout="page"
        resetKeys={[pathname]}
        showErrorDetails={import.meta.env.DEV}
        onError={(error, errorInfo) => {
          reportAppError(error, errorInfo, "Route error");
        }}
      >
        {children}
      </ErrorBoundary>
      {user ? <OnboardingTour key={user.id} /> : null}
      {user &&
      isBaseRoute(pathname) &&
      passwordSignInNoted() &&
      passkeysAvailable() ? (
        <Suspense fallback={null}>
          <PasskeyOffer key={user.id} userId={user.id} />
        </Suspense>
      ) : null}
    </AppShellLayout>
  );
}

function AppShellInner() {
  return (
    <AppShellFrame>
      <Outlet />
    </AppShellFrame>
  );
}

export function SignedInAppProviders({ children }: { children: ReactNode }) {
  return (
    <UnsavedEditsNavigation>
      <NavigationShellProvider>
        <ModerationProvider>
          <FrozenBaseLocationProvider>{children}</FrozenBaseLocationProvider>
        </ModerationProvider>
      </NavigationShellProvider>
    </UnsavedEditsNavigation>
  );
}

export function AppShell() {
  return (
    <SignedInAppProviders>
      <AppShellInner />
    </SignedInAppProviders>
  );
}
