import styles from "../styles/site.module.css";
import type { LegalContentProps } from "./legal-content";
import { MarkdownLine, MarkdownText } from "./markdown-text";
import {
  contactPage,
  openSourcePage,
  privacyPage,
  termsPage,
  type ContactPage,
} from "./text-pages";

export function ContactContent({
  page = contactPage,
  embedded,
  onNavigate,
}: LegalContentProps & { page?: ContactPage }) {
  return (
    <>
      <p className={embedded ? styles.legalParagraph : styles.contactLead}>
        {page.lead}
      </p>
      <a
        className={embedded ? styles.legalInlineLink : styles.contactEmail}
        href={`mailto:${page.email}`}
      >
        {page.email}
      </a>
      {page.note ? (
        <p
          className={embedded ? styles.legalParagraph : styles.contactLegalNote}
        >
          <MarkdownLine
            text={page.note}
            embedded={embedded}
            onNavigate={onNavigate}
          />
        </p>
      ) : null}
    </>
  );
}

export function PrivacyPolicyContent(props: LegalContentProps) {
  return <MarkdownText text={privacyPage.body} {...props} />;
}

export function TermsContent(props: LegalContentProps) {
  return <MarkdownText text={termsPage.body} {...props} />;
}

export function OpenSourceMindsetContent(props: LegalContentProps) {
  return <MarkdownText text={openSourcePage.body} {...props} />;
}
