import type {
  LandingPageContent,
  SiteContent,
  StoryContent,
} from "../content/landing-types";
import { ContactContent } from "../content/legal-content";
import { homePage, siteContent } from "../content/site-content";
import {
  MarketingFooter,
  MarketingHeader,
  MarketingLayout,
} from "../shell/marketing-shell";
import landingStyles from "../styles/landing.module.css";
import styles from "../styles/site.module.css";
import {
  LandingClosing,
  LandingExplorers,
  LandingHeader,
  LandingHero,
  LandingSections,
} from "./landing-sections";
import { PrivacyPolicyPageContent, TermsPageContent } from "./legal-pages";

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

export function ContactPageContent({
  contactEmail = "hello@curolia.com",
  logoSrc = "/icon.png",
}: {
  contactEmail?: string;
  logoSrc?: string;
}) {
  return (
    <MarketingLayout>
      <MarketingHeader logoSrc={logoSrc} />
      <main className={styles.legalPage}>
        <div className={styles.contactPanel}>
          <h1 className={styles.contactTitle}>Get in touch</h1>
          <ContactContent contactEmail={contactEmail} />
        </div>
      </main>
      <MarketingFooter />
    </MarketingLayout>
  );
}

export { PrivacyPolicyPageContent, TermsPageContent };
