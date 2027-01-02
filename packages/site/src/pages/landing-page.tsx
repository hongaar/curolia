import type {
  LandingClosing,
  LandingPageContent,
  SiteContent,
  StoryContent,
} from "../content/landing-types";
import {
  homePage,
  photoCreditsFor,
  siteContent,
} from "../content/site-content";
import landingStyles from "../styles/landing.module.css";
import {
  LandingClosing as LandingClosingSection,
  LandingExplorers,
  LandingHeader,
  LandingHero,
  LandingSections,
} from "./landing-sections";
import { LandingPathProvider, ThemeStyles } from "./landing-theme";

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
    <LandingPathProvider page={page}>
      <div className={landingStyles.page} data-theme={page.theme}>
        <ThemeStyles theme={page.theme} />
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
          credits={photoCreditsFor(
            [page, pageClosing(site.closing, page.closing)],
            site.photoCredits,
          )}
        />
      </div>
    </LandingPathProvider>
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
