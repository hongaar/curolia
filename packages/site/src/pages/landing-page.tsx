import type {
  LandingClosing,
  LandingPageContent,
  SiteContent,
  StoryContent,
} from "../content/landing-types";
import { homePage, siteContent } from "../content/site-content";
import landingStyles from "../styles/landing.module.css";
import tableThemeHref from "../styles/landing-theme-table.css?url";
import coastThemeHref from "../styles/landing-theme-coast.css?url";
import archiveThemeHref from "../styles/landing-theme-archive.css?url";
import nightThemeHref from "../styles/landing-theme-night.css?url";
import {
  LandingClosing as LandingClosingSection,
  LandingExplorers,
  LandingHeader,
  LandingHero,
  LandingSections,
} from "./landing-sections";

/**
 * The end of a page: the shared one from `site.json`, with the parts this page
 * fills in itself. The editor saves a part left empty as an empty object.
 */
export function pageClosing(
  shared: LandingClosing,
  own: Partial<LandingClosing> = {},
): LandingClosing {
  const ownPhoto = own.photo?.src ? own.photo : undefined;
  return {
    photo: ownPhoto ?? shared.photo,
    photoCaption: ownPhoto ? own.photoCaption : shared.photoCaption,
    openSource: own.openSource?.title?.length
      ? own.openSource
      : shared.openSource,
    cta: own.cta?.title ? own.cta : shared.cta,
  };
}

/** The stylesheet of each look other than the main map's. */
const themeHrefs = {
  table: tableThemeHref,
  coast: coastThemeHref,
  archive: archiveThemeHref,
  night: nightThemeHref,
};

export function LandingPage({
  logoSrc = "/icon.png",
  page = homePage,
  site = siteContent,
}: {
  logoSrc?: string;
  /** A page from `content/pages/`. */
  page?: LandingPageContent;
  site?: SiteContent;
} = {}) {
  return (
    <div className={landingStyles.page} data-theme={page.theme}>
      {page.theme && page.theme !== "map" ? (
        <link
          rel="stylesheet"
          href={themeHrefs[page.theme]}
          precedence="default"
        />
      ) : null}
      <LandingHeader logoSrc={logoSrc} header={site.header} />
      <main>
        <LandingHero hero={page.hero} />
        <LandingSections sections={page.sections} />
        {page.explorers ? (
          <LandingExplorers explorers={page.explorers} />
        ) : null}
      </main>
      <LandingClosingSection
        closing={pageClosing(site.closing, page.closing)}
        footer={site.footer}
      />
    </div>
  );
}

/** A story on its own, as the content editor shows it while it is written. */
export function LandingStoryPage({ story }: { story: StoryContent }) {
  return (
    <div className={landingStyles.page}>
      <main>
        <LandingSections
          sections={[
            {
              ...story,
              paragraphs: Array.isArray(story.paragraphs)
                ? story.paragraphs
                : [],
              prints: Array.isArray(story.prints) ? story.prints : [],
              kind: "story",
              id: "story",
            },
          ]}
        />
      </main>
    </div>
  );
}
