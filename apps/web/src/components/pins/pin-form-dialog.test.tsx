import { PinFormDialog } from "@/components/pins/pin-form-dialog";
import type { Pin } from "@/types/database";
import { googlePhotosPluginManifest } from "@curolia/plugin-google-photos";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { cleanup, fireEvent, render } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { afterEach, describe, expect, it, vi } from "vitest";

vi.mock("@/lib/supabase", () => {
  /** Chainable query stub: every filter returns itself and awaits to no rows. */
  const query = (table: string) => {
    const row = table === "user_plugins" ? { enabled: true } : null;
    const chain: object = new Proxy(
      {},
      {
        get: (_target, prop) => {
          if (prop === "then") {
            return (resolve: (value: unknown) => void) =>
              resolve({ data: [], error: null });
          }
          if (prop === "maybeSingle" || prop === "single") {
            return () => Promise.resolve({ data: row, error: null });
          }
          return () => chain;
        },
      },
    );
    return chain;
  };
  return { supabase: { from: query } };
});
vi.mock("@/providers/auth-provider", () => ({
  useAuth: () => ({ user: { id: "user-1" } }),
}));
vi.mock("@/providers/map-context", () => ({
  useMap: () => ({ maps: [], refetch: vi.fn() }),
}));
vi.mock("@/lib/use-enabled-plugins", () => ({
  useEnabledPlugins: () => ({ plugins: [googlePhotosPluginManifest] }),
}));

const pin = {
  id: "pin-1",
  map_id: "map-1",
  title: "Lisbon",
  description: null,
  date: "2026-07-01",
  end_date: "2026-07-03",
  lat: 38.7,
  lng: -9.1,
  geocode: null,
  location_label_detail: null,
} as unknown as Pin;

async function searchTextAfterEditing(start: string, end: string) {
  const view = render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter>
        <PinFormDialog
          open
          onOpenChange={() => {}}
          mapId="map-1"
          pin={pin}
          layout="page"
        />
      </MemoryRouter>
    </QueryClientProvider>,
  );
  fireEvent.change(view.getByLabelText("Start date"), {
    target: { value: start },
  });
  fireEvent.change(view.getByLabelText("End date"), {
    target: { value: end },
  });
  fireEvent.click(
    await view.findByRole("button", { name: "Select from Google Photos" }),
  );
  const dialog = await view.findByRole("dialog");
  return dialog.textContent;
}

describe("PinFormDialog Google Photos dates", () => {
  afterEach(cleanup);

  it("uses the unsaved form dates", async () => {
    expect(await searchTextAfterEditing("2026-08-10", "2026-08-12")).toContain(
      "August 10, 2026 - August 12, 2026",
    );
  });

  it("uses only the start date while the end date is still before it", async () => {
    const text = await searchTextAfterEditing("2026-08-10", "2026-07-03");
    expect(text).toContain("August 10, 2026");
    expect(text).not.toContain("July 3, 2026");
  });

  it("uses only the end date when the start date is cleared", async () => {
    const text = await searchTextAfterEditing("", "2026-08-12");
    expect(text).toContain("August 12, 2026");
    expect(text).not.toContain(" - August 12, 2026");
  });
});

describe("PinFormDialog unsaved edits", () => {
  afterEach(cleanup);

  const show = () => {
    const onOpenChange = vi.fn();
    const view = render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <PinFormDialog
            open
            onOpenChange={onOpenChange}
            mapId="map-1"
            pin={pin}
          />
        </MemoryRouter>
      </QueryClientProvider>,
    );
    return { view, onOpenChange };
  };

  it("closes at once when nothing changed", () => {
    const { view, onOpenChange } = show();
    fireEvent.click(view.getByRole("button", { name: "Cancel" }));
    expect(onOpenChange).toHaveBeenCalledWith(false);
  });

  it("asks before it drops a changed title or a link that was not added", async () => {
    for (const [field, value] of [
      ["Title", "Porto"],
      ["https://example.com/page", "https://example.org"],
    ]) {
      const { view, onOpenChange } = show();
      const input =
        view.queryByLabelText(field!) ?? view.getByPlaceholderText(field!);
      fireEvent.change(input, { target: { value } });
      fireEvent.click(view.getByRole("button", { name: "Close" }));
      await view.findByText("Discard your changes?");
      expect(onOpenChange).not.toHaveBeenCalled();
      fireEvent.click(view.getByText("Discard"));
      expect(onOpenChange).toHaveBeenCalledWith(false);
      cleanup();
    }
  });

  it("closes without asking once it is saved", async () => {
    const { view, onOpenChange } = show();
    fireEvent.change(view.getByLabelText("Title"), {
      target: { value: "Porto" },
    });
    fireEvent.click(view.getByRole("button", { name: "Save" }));
    await vi.waitFor(() => expect(onOpenChange).toHaveBeenCalledWith(false));
    expect(view.queryByText("Discard your changes?")).toBeNull();
  });
});
