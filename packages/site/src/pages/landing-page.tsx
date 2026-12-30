import type {
  LandingPageContent,
  SiteContent,
  StoryContent,
} from "../content/landing-types";
import { homePage, siteContent } from "../content/site-content";
import landingStyles from "../styles/landing.module.css";
import {
  LandingClosing,
  LandingExplorers,
  LandingHeader,
  LandingHero,
  LandingSections,
} from "./landing-sections";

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
    <div className={landingStyles.page}>
      <LandingHeader logoSrc={logoSrc} header={site.header} />
      <main>
        <LandingHero hero={page.hero} />
        <LandingSections sections={page.sections} />
        {page.explorers ? (
          <LandingExplorers explorers={page.explorers} />
        ) : null}
      </main>
      <LandingClosing closing={page.closing} footer={site.footer} />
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
