type FeatureFlagDefinition = {
  /** Value for everyone who does not override the flag. */
  defaultValue: boolean;
};

/**
 * Product feature toggles. To add one, add an entry here, with a comment that says
 * what it turns on for whoever has to decide about it later (a comment, so that
 * the words stay out of the app's first load), and read
 * `featureFlags.<name>`. Remove the entry and the losing code path once the
 * choice is final.
 *
 * The first of these that is set wins:
 * 1. This browser's own choice, set by opening the app with
 *    `?feature=<name>:on`, `:off`, or `:reset` to clear it.
 * 2. The build variable `VITE_FEATURE_<NAME>`, e.g.
 *    `VITE_FEATURE_HOME_RECENTLY_VISITED=true`.
 * 3. `defaultValue`.
 *
 * Flags are fixed while the app is open. They are visible to users, so never
 * use one to protect data.
 */
const definitions = {
  /** Show the "Recently visited" stream on the home feed. Visits are always recorded. */
  homeRecentlyVisited: { defaultValue: false },
  /** Show all photos of a pin in a grid in the side sheet next to the map, like the pin page. Off: a strip that scrolls sideways. */
  sideSheetPhotoGrid: { defaultValue: true },
  /** Show all photos of a pin in a grid in the bottom sheet on phones, like the pin page. Off: a strip that scrolls sideways. */
  bottomSheetPhotoGrid: { defaultValue: true },
  /** On maps with dated pins, offer a panel below the map with the pins in order of date. It starts collapsed to a handle. Off: no handle. */
  timelineView: { defaultValue: true },
  /** In the Android app, draw the map with native code instead of in the web view. Unfinished: photo markers, hillshades and the welcome tour are missing. Off: the web map. */
  nativeMap: { defaultValue: false },
  /** In the Android app, draw a map's blog and gallery with native code instead of in the web view. Unfinished: the owner's card and the shrinking header are missing. Off: the web pages. */
  nativeLists: { defaultValue: false },
  /** In the Android app, draw a pin's page with native code instead of in the web view. Unfinished: the linked place and the Last.fm section are missing. Off: the web page. */
  nativePin: { defaultValue: false },
  /** In the Android app, change a pin's title, days, text and tags on a native screen instead of in the web view. Unfinished: the place, photos and links still open the web's form. Off: the web's form. */
  nativePinEdit: { defaultValue: false },
  /** In the Android app, draw sign in, sign up and forgot password with native code instead of in the web view. Unfinished: signing in with a passkey is missing. Off: the web pages. */
  nativeSignIn: { defaultValue: false },
  /** In the Android app, draw the settings (theme and notification preferences) with native code instead of in the web view. Off: the web page. */
  nativeSettings: { defaultValue: false },
  /** In the Android app, draw the person's own profile form with native code instead of in the web view. Unfinished: the Gravatar picture and the warning about public maps on a private profile are missing. Off: the web page. */
  nativeProfile: { defaultValue: false },
  /** In the Android app, draw a map's settings (name, icon, style, description, views and route lines) with native code instead of in the web view. Unfinished: the cover photo, sharing and plugins open the web page. Off: the web page. */
  nativeMapSettings: { defaultValue: false },
  /** In the Android app, draw the page that accepts or declines a map invitation with native code instead of in the web view. Off: the web page. */
  nativeInvitations: { defaultValue: false },
  /** In the Android app, draw What's new (the app's news and recently updated public maps) with native code instead of in the web view. Off: the web page. */
  nativeWhatsNew: { defaultValue: false },
  /** In the Android app, draw the list of plugins and their switches with native code instead of in the web view. Linking an account and a plugin's own options stay on the web page. Off: the web page. */
  nativePlugins: { defaultValue: false },
  /** In the Android app, draw a person's public profile (name, followers, follow button and maps) with native code instead of in the web view. Off: the web page. */
  nativePublicProfile: { defaultValue: false },
  /** In the Android app, draw contact, privacy, terms, open source, the licenses, the API docs and the API keys with native code instead of in the web view. Off: the web pages. */
  nativeSmallPages: { defaultValue: false },
} satisfies Record<string, FeatureFlagDefinition>;

export type FeatureFlag = keyof typeof definitions;

const flagNames = Object.keys(definitions) as FeatureFlag[];

function storageKey(flag: FeatureFlag): string {
  return `curolia:feature:${flag}`;
}

function envName(flag: FeatureFlag): string {
  return `VITE_FEATURE_${flag.replace(/[A-Z]/g, "_$&").toUpperCase()}`;
}

function envValue(flag: FeatureFlag): boolean | null {
  const raw = import.meta.env[envName(flag)]?.trim().toLowerCase();
  if (raw === "true" || raw === "1") return true;
  if (raw === "false" || raw === "0") return false;
  return null;
}

function storeChoicesFromUrl(): void {
  for (const choice of new URLSearchParams(location.search).getAll("feature")) {
    const [name, value] = choice.split(":");
    const flag = flagNames.find((candidate) => candidate === name);
    if (!flag) continue;
    if (value === "on" || value === "off") {
      localStorage.setItem(storageKey(flag), value);
    } else if (value === "reset") {
      localStorage.removeItem(storageKey(flag));
    }
  }
}

function browserValue(flag: FeatureFlag): boolean | null {
  const stored = localStorage.getItem(storageKey(flag));
  return stored === "on" ? true : stored === "off" ? false : null;
}

function resolveFlags(): Readonly<Record<FeatureFlag, boolean>> {
  const flags = Object.fromEntries(
    flagNames.map((flag) => [
      flag,
      envValue(flag) ?? definitions[flag].defaultValue,
    ]),
  ) as Record<FeatureFlag, boolean>;

  if (typeof window === "undefined") return flags;
  try {
    storeChoicesFromUrl();
    for (const flag of flagNames)
      flags[flag] = browserValue(flag) ?? flags[flag];
  } catch {
    // Storage can be blocked; everyone then gets the shared value.
  }
  return flags;
}

export const featureFlags = resolveFlags();
