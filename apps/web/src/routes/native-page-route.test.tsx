import NativePageRoute from "@/routes/native-page-route";
import { render } from "@testing-library/react";
import { createMemoryRouter, RouterProvider } from "react-router-dom";
import { beforeEach, expect, it, vi } from "vitest";
import { useNativeScreen } from "@/hooks/use-native-screen";

vi.mock("@/hooks/use-native-screen", () => ({ useNativeScreen: vi.fn() }));
vi.mock("@/lib/native-pages", () => ({
  nativePageParams: async (page: string) => ({ page }),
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
