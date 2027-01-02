import { PageBackButton } from "@/components/layout/page-back-button";
import { fetchIsAppAdmin, IS_APP_ADMIN_QUERY_KEY } from "@/lib/changelog";
import { formatTimeAgo } from "@/lib/format-time-ago";
import {
  CONTENT_REPORTS_QUERY_KEY,
  fetchContentReports,
  moderationErrorMessage,
  reportReasonLabel,
  resolveContentReport,
  restoreMap,
  unsuspendAccount,
  type ContentReport,
  type ReportAction,
  type ReportTargetType,
} from "@/lib/moderation";
import { publicProfileHref } from "@/lib/profile-route";
import { Badge } from "@curolia/ui/badge";
import { Button } from "@curolia/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@curolia/ui/card";
import {
  AppPageLayout,
  PageHeader,
  PageHeaderLead,
  PageHeaderTitle,
  PageInlineActions,
  PageMuted,
  PagePanel,
  PageTextLink,
} from "@curolia/ui/page";
import { Stack } from "@curolia/ui/stack";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState, type ReactNode } from "react";
import { useNavigate } from "react-router-dom";
import { toast } from "sonner";

const TYPE_LABELS: Record<ReportTargetType, string> = {
  profile: "Profile",
  map: "Map",
  pin: "Pin",
  comment: "Comment",
};

const ACTION_LABELS: Record<ReportAction, string> = {
  dismiss: "Dismissed",
  delete_comment: "Comment deleted",
  hide_map: "Map hidden",
  suspend_account: "Account suspended",
};

/** What was reported, as it was at that moment. */
type Snapshot = {
  title?: string | null;
  text?: string | null;
  path?: string | null;
};

function AppLink({ to, children }: { to: string; children: ReactNode }) {
  const navigate = useNavigate();
  return (
    <PageTextLink
      href={to}
      onClick={(e) => {
        e.preventDefault();
        void navigate(to);
      }}
    >
      {children}
    </PageTextLink>
  );
}

function ReportCard({
  report,
  busy,
  onRun,
}: {
  report: ContentReport;
  busy: boolean;
  onRun: (
    work: () => Promise<void>,
    done: string,
    question?: string,
  ) => Promise<void>;
}) {
  const snapshot = (report.snapshot ?? {}) as Snapshot;
  const name = snapshot.title?.trim() || "Untitled";
  // A comment has no name of its own; its snapshot holds the writer's.
  const title = report.target_type === "comment" ? `Comment by ${name}` : name;
  const open = report.status === "open";
  const maker =
    report.target_user_name?.trim() || report.target_user_slug || "this person";

  const resolve = (action: ReportAction, question?: string) =>
    void onRun(
      () => resolveContentReport(report.id, action),
      ACTION_LABELS[action],
      question,
    );

  return (
    <Card size="sm">
      <CardHeader>
        <CardTitle>
          {snapshot.path ? (
            <AppLink to={snapshot.path}>{title}</AppLink>
          ) : (
            <span>{title}</span>
          )}
        </CardTitle>
        <CardDescription>
          Reported {formatTimeAgo(report.created_at)}
          {report.reporter_slug ? (
            <>
              {" by "}
              <AppLink to={publicProfileHref(report.reporter_slug)}>
                {report.reporter_name?.trim() || report.reporter_slug}
              </AppLink>
            </>
          ) : null}
        </CardDescription>
      </CardHeader>
      <CardContent>
        <Stack gap="md">
          <Stack direction="row" gap="sm" wrap>
            <Badge variant="secondary">{TYPE_LABELS[report.target_type]}</Badge>
            <Badge variant="outline">{reportReasonLabel(report.reason)}</Badge>
            {report.map_hidden ? (
              <Badge variant="outline">Map hidden</Badge>
            ) : null}
            {report.target_user_suspended ? (
              <Badge variant="outline">Account suspended</Badge>
            ) : null}
            {!open && report.action ? (
              <Badge variant="outline">{ACTION_LABELS[report.action]}</Badge>
            ) : null}
          </Stack>
          {snapshot.text ? <span>{snapshot.text}</span> : null}
          {report.details ? (
            <PageMuted>Note from the reporter: {report.details}</PageMuted>
          ) : null}
          {report.target_user_slug ? (
            <PageMuted>
              Made by{" "}
              <AppLink to={publicProfileHref(report.target_user_slug)}>
                {maker}
              </AppLink>
              {report.map_name ? `, on the map "${report.map_name}"` : null}
            </PageMuted>
          ) : null}
          <PageInlineActions spaced="none">
            {open ? (
              <>
                <Button
                  size="sm"
                  variant="outline"
                  disabled={busy}
                  onClick={() => resolve("dismiss")}
                >
                  Dismiss
                </Button>
                {report.comment_exists ? (
                  <Button
                    size="sm"
                    variant="destructive"
                    disabled={busy}
                    onClick={() =>
                      resolve(
                        "delete_comment",
                        "Delete this comment? This can't be undone.",
                      )
                    }
                  >
                    Delete comment
                  </Button>
                ) : null}
                {report.map_id && report.map_name && !report.map_hidden ? (
                  <Button
                    size="sm"
                    variant="destructive"
                    disabled={busy}
                    onClick={() =>
                      resolve(
                        "hide_map",
                        `Hide the map "${report.map_name}"? It becomes private until you restore it, and its owner is told.`,
                      )
                    }
                  >
                    Hide map
                  </Button>
                ) : null}
                {report.target_user_slug && !report.target_user_suspended ? (
                  <Button
                    size="sm"
                    variant="destructive"
                    disabled={busy}
                    onClick={() =>
                      resolve(
                        "suspend_account",
                        `Suspend ${maker}? Their profile and maps become private and they can't comment, until you lift it. They are told.`,
                      )
                    }
                  >
                    Suspend account
                  </Button>
                ) : null}
              </>
            ) : null}
            {report.map_id &&
            report.map_hidden &&
            !report.target_user_suspended ? (
              <Button
                size="sm"
                variant="outline"
                disabled={busy}
                onClick={() =>
                  void onRun(() => restoreMap(report.map_id), "Map restored")
                }
              >
                Restore map
              </Button>
            ) : null}
            {report.target_user_suspended ? (
              <Button
                size="sm"
                variant="outline"
                disabled={busy}
                onClick={() =>
                  void onRun(
                    () => unsuspendAccount(report.target_user_id),
                    "Suspension lifted",
                  )
                }
              >
                Lift suspension
              </Button>
            ) : null}
          </PageInlineActions>
        </Stack>
      </CardContent>
    </Card>
  );
}

function ReportsList() {
  const qc = useQueryClient();
  const [closed, setClosed] = useState(false);
  const [busy, setBusy] = useState(false);
  const reportsQuery = useQuery({
    queryKey: [...CONTENT_REPORTS_QUERY_KEY, closed],
    queryFn: () => fetchContentReports(closed),
  });
  const reports = reportsQuery.data ?? [];

  async function run(
    work: () => Promise<void>,
    done: string,
    question?: string,
  ) {
    if (question && !window.confirm(question)) return;
    setBusy(true);
    try {
      await work();
      toast.success(done);
    } catch (error) {
      toast.error(moderationErrorMessage(error, "That didn't work."));
    }
    await qc.invalidateQueries({ queryKey: CONTENT_REPORTS_QUERY_KEY });
    setBusy(false);
  }

  return (
    <Stack gap="lg">
      <PageInlineActions spaced="none">
        <Button
          size="sm"
          variant={closed ? "outline" : "default"}
          aria-pressed={!closed}
          onClick={() => setClosed(false)}
        >
          Open
        </Button>
        <Button
          size="sm"
          variant={closed ? "default" : "outline"}
          aria-pressed={closed}
          onClick={() => setClosed(true)}
        >
          Closed
        </Button>
      </PageInlineActions>
      {reportsQuery.isLoading ? (
        <PageMuted>Loading…</PageMuted>
      ) : reportsQuery.isError ? (
        <PageMuted>We couldn't load the reports.</PageMuted>
      ) : reports.length === 0 ? (
        <PageMuted>
          {closed ? "No closed reports yet." : "No open reports."}
        </PageMuted>
      ) : (
        reports.map((report) => (
          <ReportCard key={report.id} report={report} busy={busy} onRun={run} />
        ))
      )}
    </Stack>
  );
}

/** Where app admins act on what people reported. */
export function ReportsPage() {
  const adminQuery = useQuery({
    queryKey: IS_APP_ADMIN_QUERY_KEY,
    queryFn: fetchIsAppAdmin,
  });

  return (
    <AppPageLayout toolbar={<PageBackButton />}>
      <PagePanel>
        <Stack gap="xl">
          <PageHeader>
            <PageHeaderTitle>Reports</PageHeaderTitle>
            <PageHeaderLead>
              Profiles, maps, pins and comments that people reported.
            </PageHeaderLead>
          </PageHeader>
          {adminQuery.isPending ? (
            <PageMuted>Loading…</PageMuted>
          ) : adminQuery.data ? (
            <ReportsList />
          ) : (
            <PageMuted>Only admins can see reports.</PageMuted>
          )}
        </Stack>
      </PagePanel>
    </AppPageLayout>
  );
}
