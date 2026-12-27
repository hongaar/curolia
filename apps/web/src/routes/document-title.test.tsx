import { usePageTitle } from "@/hooks/use-page-title";
import { mapViewPageTitle } from "@/lib/page-title";
import { DocumentTitle } from "@/routes/document-title";
import { act, render } from "@testing-library/react";
import {
  createMemoryRouter,
  Outlet,
  RouterProvider,
  Routes,
  Route,
} from "react-router-dom";
import { beforeEach, describe, expect, it } from "vitest";

function Screen({ title }: { title: string | null }) {
  usePageTitle(title);
  return null;
}

function setup(path: string, pinTitle: string | null = "Paris — Curolia") {
  const router = createMemoryRouter(
    [
      {
        path: "*",
        element: (
          <>
            <DocumentTitle />
            {/* The map stays mounted under stacked screens at its own location. */}
            <Routes location="/joram/europe/map">
              <Route path="*" element={<Screen title="Europe — Curolia" />} />
            </Routes>
            <Outlet />
          </>
        ),
        children: [
          {
            path: "joram/europe/pin/paris",
            element: <Screen title={pinTitle} />,
          },
          { path: "*", element: null },
        ],
      },
    ],
    { initialEntries: [path] },
  );
  render(<RouterProvider router={router} />);
  return (to: string | number) =>
    act(() => router.navigate(to as unknown as string));
}

describe("DocumentTitle", () => {
  beforeEach(() => {
    document.title = "Server title";
  });

  it("follows the current screen, ignoring the map mounted underneath", async () => {
    const go = setup("/joram/europe/map");
    expect(document.title).toBe("Europe — Curolia");
    await go("/joram/europe/pin/paris");
    expect(document.title).toBe("Paris — Curolia");
    await go("/settings");
    expect(document.title).toBe("Settings — Curolia");
    await go("/privacy");
    expect(document.title).toBe("Privacy Policy — Curolia");
    await go("/joram/europe/map");
    expect(document.title).toBe("Europe — Curolia");
  });

  it("keeps the server title until the first screen has loaded", () => {
    setup("/joram/europe/pin/paris", null);
    expect(document.title).toBe("Server title");
  });

  it("drops the previous screen's title while the next one loads", async () => {
    const go = setup("/settings", null);
    await go("/joram/europe/pin/paris");
    expect(document.title).toBe("Curolia");
  });
});

describe("mapViewPageTitle", () => {
  it("names the open pin first, else the view", () => {
    expect(mapViewPageTitle("map", "Europe")).toBe("Europe — Curolia");
    expect(mapViewPageTitle("blog", "Europe")).toBe("Europe — Curolia blog");
    expect(mapViewPageTitle("map", "Europe", "Paris")).toBe(
      "Paris — Europe — Curolia",
    );
  });
});
