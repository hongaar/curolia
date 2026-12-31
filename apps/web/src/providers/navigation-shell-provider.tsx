/* eslint-disable react-refresh/only-export-components -- Provider module also exports useNavigationShell */
import { NewMapDialog } from "@/components/layout/new-map-dialog";
import {
  createContext,
  lazy,
  Suspense,
  useCallback,
  useContext,
  useMemo,
  useState,
  type ReactNode,
} from "react";

// Few visits open it, so it stays out of every page's first load.
const AboutDialog = lazy(() =>
  import("@/components/about/about-dialog").then((m) => ({
    default: m.AboutDialog,
  })),
);

const APP_VERSION = import.meta.env.VITE_APP_VERSION ?? "0.0.0";

export type NavigationShellContextValue = {
  openNewMapDialog: () => void;
  openAboutDialog: () => void;
};

const NavigationShellContext =
  createContext<NavigationShellContextValue | null>(null);

export function NavigationShellProvider({ children }: { children: ReactNode }) {
  const [newMapOpen, setNewMapOpen] = useState(false);
  const [aboutOpen, setAboutOpen] = useState(false);
  const [aboutRequested, setAboutRequested] = useState(false);

  const openNewMapDialog = useCallback(() => {
    setNewMapOpen(true);
  }, []);

  const openAboutDialog = useCallback(() => {
    setAboutRequested(true);
    setAboutOpen(true);
  }, []);

  const value = useMemo(
    (): NavigationShellContextValue => ({
      openNewMapDialog,
      openAboutDialog,
    }),
    [openNewMapDialog, openAboutDialog],
  );

  return (
    <NavigationShellContext.Provider value={value}>
      {children}
      <NewMapDialog open={newMapOpen} onOpenChange={setNewMapOpen} />
      {aboutRequested ? (
        <Suspense fallback={null}>
          <AboutDialog
            open={aboutOpen}
            onOpenChange={setAboutOpen}
            version={APP_VERSION}
          />
        </Suspense>
      ) : null}
    </NavigationShellContext.Provider>
  );
}

export function useNavigationShell(): NavigationShellContextValue {
  const ctx = useContext(NavigationShellContext);
  if (!ctx) {
    throw new Error(
      "useNavigationShell must be used inside NavigationShellProvider",
    );
  }
  return ctx;
}
