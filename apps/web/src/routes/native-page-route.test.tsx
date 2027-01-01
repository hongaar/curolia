import NativePageRoute from "@/routes/native-page-route";
import { App } from "@capacitor/app";
import { act, render } from "@testing-library/react";
import { createMemoryRouter, RouterProvider } from "react-router-dom";
import { beforeEach, expect, it, vi } from "vitest";
import { useNativeScreen } from "@/hooks/use-native-screen";

vi.mock("@/hooks/use-native-screen", () => ({ useNativeScreen: vi.fn() }));
vi.mock("@/lib/native-pages", () => ({
  nativePageParams: async (page: string) => ({ page }),
}));

vi.mock("@capacitor/app", () => ({
  App: { addListener: vi.fn(async () => ({ remove: vi.fn() })) },
}));

beforeEach(() => vi.mocked(useNativeScreen).mockClear());

it.each([
  ["/contact", "text", "contact"],
  ["/privacy/", "text", "privacy"],
  ["/licenses", "licenses", "licenses"],
  ["/developers", "developers", "developers"],
])("opens the native screen of %s", async (path, name, page) => {
  const router = createMemoryRouter(
    [{ path: "*", element: <NativePageRoute /> }],
    { initialEntries: [path] },
  );
  render(<RouterProvider router={router} />);
  await vi.waitFor(() =>
    expect(useNativeScreen).toHaveBeenLastCalledWith(name, {
      enabled: true,
      params: { page },
    }),
  );
});

it("goes back with Android's back button", async () => {
  const router = createMemoryRouter(
    [
      { path: "/map", element: null },
      { path: "*", element: <NativePageRoute /> },
    ],
    { initialEntries: ["/map", "/privacy"] },
  );
  render(<RouterProvider router={router} />);
  const [event, goBack] = vi.mocked(App.addListener).mock.lastCall!;
  expect(event).toBe("backButton");
  await act(async () => (goBack as () => void)());
  expect(router.state.location.pathname).toBe("/map");
});
