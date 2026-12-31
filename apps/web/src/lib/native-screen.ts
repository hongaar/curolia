import { Capacitor, registerPlugin } from "@capacitor/core";

type Listener = { remove(): Promise<void> };

/** What a native screen needs to know from the web app, such as which map is open. */
export type NativeScreenParams = Record<string, string | null>;

export type NativeScreenPlugin = {
  show(options: { name: string; params?: NativeScreenParams }): Promise<void>;
  hide(options: { name: string }): Promise<void>;
  addListener(event: "back", listener: () => void): Promise<Listener>;
  addListener(
    event: "navigate",
    listener: (data: { path: string }) => void,
  ): Promise<Listener>;
};

/**
 * Screens the Android app draws itself, by the name its `NativeScreenPlugin.kt` knows.
 * Keep in step with `apps/mobile/parity.json`.
 */
export const nativeScreens = ["notifications", "map"] as const;

export type NativeScreenName = (typeof nativeScreens)[number];

export function hasNativeScreens(
  platform: string = Capacitor.getPlatform(),
): boolean {
  return platform === "android";
}

export const nativeScreenPlugin =
  registerPlugin<NativeScreenPlugin>("NativeScreen");

/**
 * Shows a native screen for as long as its route is open. The router stays in charge: the
 * screen's back arrow and links arrive as `onBack` and `onNavigate`. Returns how to close it.
 */
export function openNativeScreen(
  name: NativeScreenName,
  handlers: { onBack(): void; onNavigate(path: string): void },
  params: NativeScreenParams = {},
  plugin: NativeScreenPlugin = nativeScreenPlugin,
): () => void {
  const listeners = [
    plugin.addListener("back", handlers.onBack),
    plugin.addListener("navigate", ({ path }) => handlers.onNavigate(path)),
  ];
  const shown = plugin.show({ name, params });
  return () => {
    for (const listener of listeners) void listener.then((l) => l.remove());
    void shown.then(() => plugin.hide({ name }));
  };
}
