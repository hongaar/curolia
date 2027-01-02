import { MarkdownText } from "../content/markdown-text";
import { ContactContent } from "../content/text-content";
import {
  contactPage,
  deleteAccountPage,
  openSourcePage,
  privacyPage,
  termsPage,
  type ContactPage,
  type TextPage,
} from "../content/text-pages";
import {
  MarketingDocumentPage,
  MarketingFooter,
  MarketingHeader,
  MarketingLayout,
} from "../shell/marketing-shell";
import { cn } from "../lib/utils";
import { TEXT_PRINTS_MAIN, TextPrints } from "./text-prints";
import styles from "../styles/site.module.css";

/** A page from `content/texts/` that is a heading and a text. */
export function TextPageContent({ page }: { page: TextPage }) {
  return (
    <MarketingDocumentPage title={page.title} prints={page.prints}>
      <MarkdownText text={page.body} />
    </MarketingDocumentPage>
  );
}

export function PrivacyPolicyPageContent() {
  return <TextPageContent page={privacyPage} />;
}

export function TermsPageContent() {
  return <TextPageContent page={termsPage} />;
}

export function OpenSourceMindsetPageContent() {
  return <TextPageContent page={openSourcePage} />;
}

/** How to delete an account, for people with and without the app. Google Play links to it. */
export function DeleteAccountInfoPageContent() {
  return <TextPageContent page={deleteAccountPage} />;
}

export function ContactPageContent({
  page = contactPage,
}: {
  page?: ContactPage;
}) {
  return (
    <MarketingLayout>
      <MarketingHeader />
      <main className={cn(styles.legalPage, TEXT_PRINTS_MAIN)}>
        <TextPrints prints={page.prints} />
        <div className={styles.contactPanel}>
          <h1 className={styles.contactTitle}>{page.title}</h1>
          <ContactContent page={page} />
        </div>
      </main>
      <MarketingFooter />
    </MarketingLayout>
  );
}
