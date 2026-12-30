import type * as React from "react";
import { Link } from "react-router-dom";

import styles from "../styles/site.module.css";

export type LegalNavTarget =
  | "contact"
  | "privacy"
  | "terms"
  | "licenses"
  | "openSource"
  | "pluginsOverview"
  | "developers";

export type LegalContentProps = {
  embedded?: boolean;
  onNavigate?: (target: LegalNavTarget) => void;
  /** Generated npm dependency licence list (injected by apps/web). */
  npmLicenses?: React.ReactNode;
};

const LEGAL_PATHS: Record<LegalNavTarget, string> = {
  contact: "/contact",
  privacy: "/privacy",
  terms: "/terms",
  licenses: "/licenses",
  openSource: "/open-source",
  pluginsOverview: "/plugins-overview",
  developers: "/developers",
};

const TARGET_BY_PATH = new Map(
  Object.entries(LEGAL_PATHS).map(([target, path]) => [
    path,
    target as LegalNavTarget,
  ]),
);

export function LegalEmbed({ children }: { children: React.ReactNode }) {
  return <div className={styles.legalEmbed}>{children}</div>;
}

export function LegalSection({
  title,
  children,
}: {
  title: string;
  children: React.ReactNode;
}) {
  return (
    <section className={styles.legalSection}>
      <h2 className={styles.legalSectionTitle}>{title}</h2>
      {children}
    </section>
  );
}

export function LegalParagraph({ children }: { children: React.ReactNode }) {
  return <p className={styles.legalParagraph}>{children}</p>;
}

export function LegalList({ children }: { children: React.ReactNode }) {
  return <ul className={styles.legalList}>{children}</ul>;
}

export function LegalNavLink({
  target,
  children,
  embedded,
  onNavigate,
}: {
  target: LegalNavTarget;
  children: React.ReactNode;
} & Pick<LegalContentProps, "embedded" | "onNavigate">) {
  if (embedded && onNavigate) {
    return (
      <button
        type="button"
        className={`${styles.legalInlineLink} ${styles.legalInlineButton}`}
        onClick={() => onNavigate(target)}
      >
        {children}
      </button>
    );
  }
  return (
    <Link className={styles.legalInlineLink} to={LEGAL_PATHS[target]}>
      {children}
    </Link>
  );
}

/** A link in a text from `content/texts/`: to a page of ours, or elsewhere. */
export function LegalInlineLink({
  to,
  children,
  embedded,
  onNavigate,
}: {
  to: string;
  children: React.ReactNode;
} & Pick<LegalContentProps, "embedded" | "onNavigate">) {
  const target = TARGET_BY_PATH.get(to);
  if (target) {
    return (
      <LegalNavLink target={target} embedded={embedded} onNavigate={onNavigate}>
        {children}
      </LegalNavLink>
    );
  }
  if (to.startsWith("/")) {
    return (
      <Link className={styles.legalInlineLink} to={to}>
        {children}
      </Link>
    );
  }
  const external = /^https?:/.test(to);
  return (
    <a
      className={styles.legalInlineLink}
      href={to}
      {...(external ? { target: "_blank", rel: "noopener noreferrer" } : {})}
    >
      {children}
    </a>
  );
}

export function OpenSourceLicensesSummaryContent({
  embedded,
  onNavigate,
  npmLicenses,
}: LegalContentProps) {
  return (
    <>
      <LegalParagraph>
        Curolia is built with open source software. The summary below covers map
        data and 3rd party dependency licences shipped with the web app.
      </LegalParagraph>

      <LegalSection title="Map tiles and data">
        <LegalParagraph>
          Interactive maps use vector tiles and styles from{" "}
          <a
            className={styles.legalInlineLink}
            href="https://openfreemap.org"
            target="_blank"
            rel="noopener noreferrer"
          >
            OpenFreeMap
          </a>{" "}
          (including Positron, Dark, and Liberty styles). Maps set to satellite
          view use imagery from{" "}
          <a
            className={styles.legalInlineLink}
            href="https://www.esri.com/en-us/legal/terms/full-master-agreement"
            target="_blank"
            rel="noopener noreferrer"
          >
            Esri
          </a>
          ; optional place labels use OpenFreeMap vector tiles. Optional
          hillshades may use elevation data from{" "}
          <a
            className={styles.legalInlineLink}
            href="https://mapterhorn.com/attribution"
            target="_blank"
            rel="noopener noreferrer"
          >
            Mapterhorn
          </a>
          . Underlying geographic data includes contributions from{" "}
          <a
            className={styles.legalInlineLink}
            href="https://www.openstreetmap.org/copyright"
            target="_blank"
            rel="noopener noreferrer"
          >
            OpenStreetMap
          </a>{" "}
          contributors, available under the{" "}
          <a
            className={styles.legalInlineLink}
            href="https://opendatacommons.org/licenses/odbl/"
            target="_blank"
            rel="noopener noreferrer"
          >
            Open Database License (ODbL)
          </a>
          .
        </LegalParagraph>
      </LegalSection>

      <LegalSection title="App dependencies">
        {npmLicenses ? (
          <>
            <LegalParagraph>
              The website and app uses various 3rd party dependencies.
            </LegalParagraph>
            <details className={styles.legalDetails}>
              <summary className={styles.legalSummary}>
                View complete list
              </summary>
              <div className={styles.legalDetailsPanel}>{npmLicenses}</div>
            </details>
          </>
        ) : (
          <LegalParagraph>
            The complete dependency licence list for all production packages
            used by the web app is available on the{" "}
            {embedded && onNavigate ? (
              <button
                type="button"
                className={`${styles.legalInlineLink} ${styles.legalInlineButton}`}
                onClick={() => onNavigate("licenses")}
              >
                open source licenses
              </button>
            ) : (
              <Link className={styles.legalInlineLink} to="/licenses">
                open source licenses
              </Link>
            )}{" "}
            page.
          </LegalParagraph>
        )}
      </LegalSection>

      <LegalSection title="Related">
        <LegalParagraph>
          See also{" "}
          <LegalNavLink
            target="openSource"
            embedded={embedded}
            onNavigate={onNavigate}
          >
            Open source at Curolia
          </LegalNavLink>
          ,{" "}
          <LegalNavLink
            target="privacy"
            embedded={embedded}
            onNavigate={onNavigate}
          >
            Privacy Policy
          </LegalNavLink>
          ,{" "}
          <LegalNavLink
            target="terms"
            embedded={embedded}
            onNavigate={onNavigate}
          >
            Terms and Conditions
          </LegalNavLink>
          , and{" "}
          <LegalNavLink
            target="contact"
            embedded={embedded}
            onNavigate={onNavigate}
          >
            Contact
          </LegalNavLink>
          .
        </LegalParagraph>
      </LegalSection>
    </>
  );
}
