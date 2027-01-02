// @vitest-environment jsdom
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { cleanup, render, screen, waitFor } from "@testing-library/react";
import { ThemeProvider } from "next-themes";
import { MemoryRouter } from "react-router-dom";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { AppSettingsPage } from "./app-settings-page";

const { maybeSingle } = vi.hoisted(() => ({ maybeSingle: vi.fn() }));

vi.mock("@/lib/supabase", () => ({
  supabase: {
    from: () => ({ select: () => ({ eq: () => ({ maybeSingle }) }) }),
    rpc: async () => ({ data: null, error: null }),
  },
}));

vi.mock("@/providers/auth-provider", () => ({
  useAuth: () => ({ user: { id: "user-1" } }),
}));

vi.mock("@/providers/map-context", () => ({
  useMap: () => ({ activeMap: null }),
}));

vi.mock("@/components/layout/page-back-button", () => ({
  PageBackButton: () => null,
}));

function renderPage() {
  render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter>
        <ThemeProvider attribute="class" defaultTheme="system" enableSystem>
          <AppSettingsPage />
        </ThemeProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("AppSettingsPage", () => {
  beforeEach(() => {
    vi.stubGlobal("matchMedia", () => ({
      matches: true,
      addListener: () => {},
      removeListener: () => {},
      addEventListener: () => {},
      removeEventListener: () => {},
    }));
  });

  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
  });

  it("marks the selected theme as pressed without disabling it", () => {
    maybeSingle.mockResolvedValue({ data: null, error: null });
    renderPage();

    const system = screen.getByRole("button", { name: "System" });
    expect(system).toBeEnabled();
    expect(system).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByRole("button", { name: "Dark" })).toHaveAttribute(
      "aria-pressed",
      "false",
    );
  });

  it("enables saving notification preferences once the profile has loaded", async () => {
    maybeSingle.mockResolvedValue({
      data: {
        id: "user-1",
        notification_email_enabled: true,
        notification_push_enabled: true,
        updated_at: "2026-12-27T00:00:00Z",
      },
      error: null,
    });
    renderPage();

    const save = () =>
      screen.getByRole("button", { name: "Save notification preferences" });
    expect(save()).toBeDisabled();
    await waitFor(() => expect(save()).toBeEnabled());
    // Only the Android app gets push notifications, and has that setting itself.
    expect(screen.getByRole("switch", { name: "Email" })).toBeInTheDocument();
    expect(screen.queryByText(/push/i)).not.toBeInTheDocument();
  });
});
