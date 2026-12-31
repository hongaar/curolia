import { describe, expect, it, vi } from "vitest";
import {
  hasNativeScreens,
  isNativeScreenOpen,
  openNativeScreen,
  type NativeScreenPlugin,
} from "./native-screen";

function fakePlugin() {
  const listeners = new Map<string, (data: never) => void>();
  const removed: string[] = [];
  const plugin = {
    show: vi.fn(async () => {}),
    hide: vi.fn(async () => {}),
    addListener: vi.fn(async (event: string, listener: () => void) => {
      listeners.set(event, listener);
      return { remove: async () => void removed.push(event) };
    }),
  };
  return {
    plugin: plugin as unknown as NativeScreenPlugin,
    show: plugin.show,
    hide: plugin.hide,
    emit: (event: string, data?: unknown) =>
      listeners.get(event)?.(data as never),
    removed,
  };
}

describe("openNativeScreen", () => {
  it("shows the screen and passes its back arrow and links to the router", async () => {
    const { plugin, show, emit } = fakePlugin();
    const onBack = vi.fn();
    const onNavigate = vi.fn();
    openNativeScreen("notifications", { onBack, onNavigate }, {}, plugin);
    await Promise.resolve();
    expect(show).toHaveBeenCalledWith({ name: "notifications", params: {} });
    emit("back");
    emit("navigate", { path: "/settings" });
    expect(onBack).toHaveBeenCalled();
    expect(onNavigate).toHaveBeenCalledWith("/settings");
  });

  it("hides the screen and stops listening when the route closes", async () => {
    const { plugin, hide, removed } = fakePlugin();
    const close = openNativeScreen(
      "notifications",
      { onBack() {}, onNavigate() {} },
      { id: "1" },
      plugin,
    );
    expect(isNativeScreenOpen()).toBe(true);
    close();
    expect(isNativeScreenOpen()).toBe(false);
    await vi.waitFor(() =>
      expect(hide).toHaveBeenCalledWith({ name: "notifications" }),
    );
    expect(removed.sort()).toEqual(["back", "navigate"]);
  });

  it("keeps a screen that was asked for again before the first one closed", async () => {
    const { plugin, show, hide } = fakePlugin();
    const handlers = { onBack() {}, onNavigate() {} };
    const closeFirst = openNativeScreen("pin", handlers, { id: "1" }, plugin);
    // React closes the covered page and opens the new one in the same step, in either order.
    const closeSecond = openNativeScreen("pin", handlers, { id: "2" }, plugin);
    closeFirst();
    await new Promise((done) => setTimeout(done));
    expect(show).toHaveBeenLastCalledWith({ name: "pin", params: { id: "2" } });
    expect(hide).not.toHaveBeenCalled();
    expect(isNativeScreenOpen()).toBe(true);

    const closeThird = (() => {
      closeSecond();
      return openNativeScreen("pin", handlers, { id: "3" }, plugin);
    })();
    await new Promise((done) => setTimeout(done));
    expect(hide).not.toHaveBeenCalled();

    closeThird();
    await vi.waitFor(() => expect(hide).toHaveBeenCalledWith({ name: "pin" }));
    expect(isNativeScreenOpen()).toBe(false);
  });
});

describe("hasNativeScreens", () => {
  it("is only true in the Android app", () => {
    expect(hasNativeScreens("android")).toBe(true);
    expect(hasNativeScreens("ios")).toBe(false);
    expect(hasNativeScreens("web")).toBe(false);
  });
});
