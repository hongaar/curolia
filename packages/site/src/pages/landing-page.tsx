import { ContactContent } from "../content/legal-content";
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
}: {
  logoSrc?: string;
} = {}) {
  return (
    <div className={landingStyles.page}>
      <LandingHeader logoSrc={logoSrc} />
      <main>
        <LandingHero />
        <LandingSections />
        <LandingExplorers />
      </main>
      <LandingClosing />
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
