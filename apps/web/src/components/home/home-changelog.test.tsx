import { HomeChangelog } from "@/components/home/home-changelog";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { cleanup, fireEvent, render, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

const { changelog } = vi.hoisted(() => ({
  changelog: { admin: false, count: 0 },
}));

vi.mock("@/providers/auth-provider", () => ({
  useAuth: () => ({ user: { id: "user-1" } }),
}));

vi.mock("@/lib/changelog", async (original) => ({
  ...(await original<typeof import("@/lib/changelog")>()),
  fetchIsAppAdmin: async () => changelog.admin,
  fetchChangelogEntries: async (limit?: number) =>
    Array.from({ length: changelog.count }, (_, index) => ({
      id: `entry-${index}`,
      published_on: "2027-01-01",
      description: `Entry ${index}`,
      image_url: null,
    })).slice(0, limit),
}));

function renderChangelog(admin: boolean, count: number) {
  changelog.admin = admin;
  changelog.count = count;
  return render(
    <QueryClientProvider client={new QueryClient()}>
      <HomeChangelog />
    </QueryClientProvider>,
  );
}

describe("HomeChangelog", () => {
  afterEach(cleanup);

  it("shows the 5 latest entries and no link to people who are not admins", async () => {
    const view = renderChangelog(false, 8);
    await view.findByText("Entry 4");
    expect(view.getAllByRole("listitem")).toHaveLength(5);
    expect(view.queryByRole("button", { name: "View all" })).toBeNull();
  });

  it("shows an admin the older entries after View all", async () => {
    const view = renderChangelog(true, 8);
    fireEvent.click(await view.findByRole("button", { name: "View all" }));
    await waitFor(() => expect(view.getAllByRole("listitem")).toHaveLength(8));
    expect(view.queryByRole("button", { name: "View all" })).toBeNull();
  });

  it("has no View all when there is nothing older", async () => {
    const view = renderChangelog(true, 5);
    await view.findByRole("button", { name: "Add changelog entry" });
    await view.findByText("Entry 4");
    expect(view.queryByRole("button", { name: "View all" })).toBeNull();
  });
});
