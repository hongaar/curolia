type FeatureFlagDefinition = {
  /** What the flag turns on, for whoever has to decide about it later. */
  description: string;
  /** Value for everyone who does not override the flag. */
  defaultValue: boolean;
};

/**
 * Product feature toggles. To add one, add an entry here and read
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
  homeRecentlyVisited: {
    description:
      'Show the "Recently visited" stream on the home feed. Visits are always recorded.',
    defaultValue: false,
  },
  sideSheetPhotoGrid: {
    description:
      "Show all photos of a pin in a grid in the side sheet next to the map, like the pin page. Off: a strip that scrolls sideways.",
    defaultValue: true,
  },
  bottomSheetPhotoGrid: {
    description:
      "Show all photos of a pin in a grid in the bottom sheet on phones, like the pin page. Off: a strip that scrolls sideways.",
    defaultValue: true,
  },
  timelineView: {
    description:
      "On maps with dated pins, offer a panel below the map with the pins in order of date. It starts collapsed to a handle. Off: no handle.",
    defaultValue: true,
  },
  nativeMap: {
    description:
      "In the Android app, draw the map with native code instead of in the web view. Unfinished: photo markers, hillshades and the welcome tour are missing. Off: the web map.",
    defaultValue: false,
  },
  nativeLists: {
    description:
      "In the Android app, draw a map's blog and gallery with native code instead of in the web view. Unfinished: the owner's card and the shrinking header are missing. Off: the web pages.",
    defaultValue: false,
  },
  nativePin: {
    description:
      "In the Android app, draw a pin's page with native code instead of in the web view. Unfinished: the linked place and the Last.fm section are missing. Off: the web page.",
    defaultValue: false,
  },
  nativePinEdit: {
    description:
      "In the Android app, change a pin's title, days, text and tags on a native screen instead of in the web view. Unfinished: the place, photos and links still open the web's form. Off: the web's form.",
    defaultValue: false,
  },
  nativeSignIn: {
    description:
      "In the Android app, draw sign in, sign up and forgot password with native code instead of in the web view. Unfinished: the logo and the map behind the form are missing. Off: the web pages.",
    defaultValue: false,
  },
  nativeSettings: {
    description:
      "In the Android app, draw the settings (theme and notification preferences) with native code instead of in the web view. Off: the web page.",
    defaultValue: false,
  },
  nativeProfile: {
    description:
      "In the Android app, draw the person's own profile form with native code instead of in the web view. Unfinished: the Gravatar picture and the warning about public maps on a private profile are missing. Off: the web page.",
    defaultValue: false,
  },
  nativeMapSettings: {
    description:
      "In the Android app, draw a map's settings (name, icon, style, description, views and route lines) with native code instead of in the web view. Unfinished: the cover photo, sharing and plugins open the web page. Off: the web page.",
    defaultValue: false,
  },
  nativeInvitations: {
    description:
      "In the Android app, draw the page that accepts or declines a map invitation with native code instead of in the web view. Off: the web page.",
    defaultValue: false,
  },
  nativeWhatsNew: {
    description:
      "In the Android app, draw What's new (the app's news and recently updated public maps) with native code instead of in the web view. Off: the web page.",
    defaultValue: false,
  },
  nativePlugins: {
    description:
      "In the Android app, draw the list of plugins and their switches with native code instead of in the web view. Linking an account and a plugin's own options stay on the web page. Off: the web page.",
    defaultValue: false,
  },
  nativePublicProfile: {
    description:
      "In the Android app, draw a person's public profile (name, followers, follow button and maps) with native code instead of in the web view. Off: the web page.",
    defaultValue: false,
  },
  nativeSmallPages: {
    description:
      "In the Android app, draw contact, privacy, terms, open source, the licenses, the API docs and the API keys with native code instead of in the web view. Off: the web pages.",
    defaultValue: false,
  },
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
