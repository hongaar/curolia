import { createContext, useContext } from "react";
import { useSearchParams } from "react-router-dom";

import type { LandingPageContent } from "../content/landing-types";
import { landingPageAt } from "../content/site-content";
import archiveThemeHref from "../styles/landing-theme-archive.css?url";
import coastThemeHref from "../styles/landing-theme-coast.css?url";
import nightThemeHref from "../styles/landing-theme-night.css?url";
import tableThemeHref from "../styles/landing-theme-table.css?url";

type Theme = LandingPageContent["theme"];

/** The stylesheet of each look other than the main map's. */
const themeHrefs = {
  table: tableThemeHref,
  coast: coastThemeHref,
  archive: archiveThemeHref,
  night: nightThemeHref,
};

export function ThemeStyles({ theme }: { theme: Theme }) {
  return theme && theme !== "map" ? (
    <link rel="stylesheet" href={themeHrefs[theme]} precedence="default" />
  ) : null;
}

/**
 * The sign in pages take over the look of the landing page someone came from.
 * Their address names that page (`/login?from=/for/food`) and not its look, so
 * they always show the look the page has now in the content editor.
 */
const FROM = "from";
const SIGN_IN_PATHS = ["/login", "/signup", "/forgot-password"];

function signInLink(to: string, from: string | null): string {
  const [path = "", query] = to.split("?");
  if (!from || !SIGN_IN_PATHS.includes(path)) return to;
  return `${path}?${query ? `${query}&` : ""}${FROM}=${from}`;
}

/** Address of the landing page around a link, when it has a look of its own. */
const LandingPathContext = createContext<string | null>(null);

export function LandingPathProvider({
  page,
  children,
}: {
  page: LandingPageContent;
  children: React.ReactNode;
}) {
  const themed = page.theme && page.theme !== "map";
  return (
    <LandingPathContext value={themed ? page.path : null}>
      {children}
    </LandingPathContext>
  );
}

/** The address for a link on a landing page. */
export function useLandingLink(to: string): string {
  return signInLink(to, useContext(LandingPathContext));
}

/** The landing page that a sign in page was opened from, if its address names one. */
function useOriginPage(): LandingPageContent | undefined {
  const [params] = useSearchParams();
  return landingPageAt(params.get(FROM) ?? "");
}

export function useOriginTheme(): Theme {
  return useOriginPage()?.theme;
}

/** Makes the links between the sign in pages keep the look. */
export function useSignInLink(): (to: string) => string {
  const from = useOriginPage()?.path ?? null;
  return (to) => signInLink(to, from);
}
