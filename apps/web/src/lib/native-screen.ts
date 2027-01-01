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
  addListener(
    event: "ask",
    listener: (data: NativeScreenAsk) => void,
  ): Promise<Listener>;
  /** The web app shows its first screen, so Android's opening screen with the logo can go. */
  ready(): Promise<void>;
  /** The chosen theme: "light", "dark" or "system". */
  theme(options: { theme: string }): Promise<void>;
  answer(options: { id: string; ok: boolean; message?: string }): Promise<void>;
};

/** Work a native screen leaves to the web app; `data` is what it needs, as JSON. */
type NativeScreenAsk = { id: string; what: string; data: string };

/**
 * Screens the Android app draws itself, by the name its `NativeScreenPlugin.kt` knows.
 * Keep in step with `apps/mobile/parity.json`.
 */
export const nativeScreens = [
  "notifications",
  "map",
  "pin",
  "pinEdit",
  "blog",
  "gallery",
  "welcome",
  "signIn",
  "forgotPassword",
  "settings",
  "profile",
  "mapSettings",
  "invitation",
  "whatsNew",
  "plugins",
  "publicProfile",
  "text",
  "licenses",
  "developers",
  "apiKeys",
] as const;

export type NativeScreenName = (typeof nativeScreens)[number];

export function hasNativeScreens(
  platform: string = Capacitor.getPlatform(),
): boolean {
  return platform === "android";
}

export const nativeScreenPlugin =
  registerPlugin<NativeScreenPlugin>("NativeScreen");

/** The screens in front, each with a number that goes up every time it is opened. */
const open = new Map<NativeScreenName, number>();
let opened = 0;

/**
 * Whether a native screen is in front of the web view. Web dialogs underneath it cannot be
 * seen, so Android's back button must not close one of those first.
 */
export function isNativeScreenOpen(): boolean {
  return open.size > 0;
}

/** How many routes will open a native screen once they know what it needs, such as which map. */
let expected = 0;

/** Counts a native screen as on its way, until the function it returns is called. */
export function expectNativeScreen(): () => void {
  expected += 1;
  return () => {
    expected -= 1;
  };
}

export function isNativeScreenExpected(): boolean {
  return expected > 0;
}

/**
 * Shows a native screen for as long as its route is open. The router stays in charge: the
 * screen's back arrow and links arrive as `onBack` and `onNavigate`. Work the screen leaves to
 * the web app, such as naming a place, arrives as `onAsk`; the screen hears whether it worked,
 * and the message of the error when it did not.
 * Returns how to close it.
 */
export function openNativeScreen(
  name: NativeScreenName,
  handlers: {
    onBack(): void;
    onNavigate(path: string): void;
    onAsk?(what: string, data: unknown): Promise<void>;
  },
  params: NativeScreenParams = {},
  plugin: NativeScreenPlugin = nativeScreenPlugin,
): () => void {
  const listeners = [
    plugin.addListener("back", handlers.onBack),
    plugin.addListener("navigate", ({ path }) => handlers.onNavigate(path)),
    plugin.addListener("ask", ({ id, what, data }) => {
      const asked = handlers.onAsk
        ? handlers.onAsk(what, JSON.parse(data))
        : Promise.reject(new Error(`Nothing answers "${what}"`));
      asked.then(
        () => void plugin.answer({ id, ok: true }),
        (error: unknown) => {
          console.error(error);
          // A screen may show the person why, as the sign in screen does.
          const message = error instanceof Error ? error.message : undefined;
          void plugin.answer({ id, ok: false, message });
        },
      );
    }),
  ];
  const shown = plugin.show({ name, params });
  const mine = ++opened;
  open.set(name, mine);
  return () => {
    for (const listener of listeners) void listener.then((l) => l.remove());
    // One pin's page can follow another's. The same screen is then asked for again before
    // this one's "hide" goes out, and that "hide" would take the new one away.
    if (open.get(name) !== mine) return;
    open.delete(name);
    void shown.then(() => {
      if (!open.has(name)) void plugin.hide({ name });
    });
  };
}
