import { MainToolbar } from "@/components/layout/main-toolbar";
import { NotificationsRealtimeSync } from "@/components/layout/notifications-realtime-sync";
import { OnboardingTour } from "@/components/onboarding/onboarding-tour";
import { FrozenBaseLocationProvider } from "@/hooks/use-frozen-base-location";
import { useNativeBackButton } from "@/hooks/use-native-back-button";
import { useStackTransitions } from "@/hooks/use-stack-transitions";
import { reportAppError } from "@/lib/bugsink";
import { isPublicProfileViewPathname } from "@/lib/profile-route";
import { isStackRoute } from "@/lib/stack-routes";
import { useAuth } from "@/providers/auth-provider";
import { ModerationProvider } from "@/providers/moderation-provider";
import { NavigationShellProvider } from "@/providers/navigation-shell-provider";
import { AppShellLayout } from "@curolia/ui/app-shell";
import { ErrorBoundary } from "@curolia/ui/error-boundary";
import { type ReactNode } from "react";
import { Outlet, useLocation } from "react-router-dom";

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
    <NavigationShellProvider>
      <ModerationProvider>
        <FrozenBaseLocationProvider>{children}</FrozenBaseLocationProvider>
      </ModerationProvider>
    </NavigationShellProvider>
  );
}

export function AppShell() {
  return (
    <SignedInAppProviders>
      <AppShellInner />
    </SignedInAppProviders>
  );
}
