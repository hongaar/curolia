/* eslint-disable react-refresh/only-export-components -- Provider module also exports useModeration */
import type { BlockTarget, ReportTarget } from "@/lib/moderation";
import { useAuth } from "@/providers/auth-provider";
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
import { useLocation, useNavigate } from "react-router-dom";

// Few visits open them, so they stay out of every page's first load.
const ReportDialog = lazy(() =>
  import("@/components/moderation/report-dialog").then((m) => ({
    default: m.ReportDialog,
  })),
);
const BlockDialog = lazy(() =>
  import("@/components/moderation/block-dialog").then((m) => ({
    default: m.BlockDialog,
  })),
);

type ModerationContextValue = {
  /** Asks why, then reports it. People who are not signed in go to the login page first. */
  openReport: (target: ReportTarget) => void;
  /** Asks to confirm, then blocks the person. */
  openBlock: (person: BlockTarget) => void;
};

const ModerationContext = createContext<ModerationContextValue | null>(null);

/** Reporting and blocking, from wherever someone else's content is shown. */
export function ModerationProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const navigate = useNavigate();
  const { pathname, search } = useLocation();
  const [report, setReport] = useState<ReportTarget | null>(null);
  const [reportOpen, setReportOpen] = useState(false);
  const [person, setPerson] = useState<BlockTarget | null>(null);
  const [blockOpen, setBlockOpen] = useState(false);

  const signedIn = Boolean(user);
  const askToSignIn = useCallback(() => {
    const next = encodeURIComponent(`${pathname}${search}`);
    void navigate(`/login?next=${next}`);
  }, [navigate, pathname, search]);

  const openReport = useCallback(
    (target: ReportTarget) => {
      if (!signedIn) return askToSignIn();
      setReport(target);
      setReportOpen(true);
    },
    [signedIn, askToSignIn],
  );

  const openBlock = useCallback(
    (target: BlockTarget) => {
      if (!signedIn) return askToSignIn();
      setPerson(target);
      setBlockOpen(true);
    },
    [signedIn, askToSignIn],
  );

  const value = useMemo(
    () => ({ openReport, openBlock }),
    [openReport, openBlock],
  );

  return (
    <ModerationContext.Provider value={value}>
      {children}
      <Suspense fallback={null}>
        {report ? (
          <ReportDialog
            key={`${report.type}-${report.id}`}
            target={report}
            open={reportOpen}
            onOpenChange={setReportOpen}
          />
        ) : null}
        {person ? (
          <BlockDialog
            person={person}
            open={blockOpen}
            onOpenChange={setBlockOpen}
          />
        ) : null}
      </Suspense>
    </ModerationContext.Provider>
  );
}

export function useModeration(): ModerationContextValue {
  const ctx = useContext(ModerationContext);
  if (!ctx) {
    throw new Error("useModeration must be used inside ModerationProvider");
  }
  return ctx;
}
