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
};

/** The generated lists of what each part of Curolia is built with (from apps/web). */
export type LicenseLists = Record<
  "website" | "android" | "ios" | "server",
  React.ReactNode
>;

const LICENSE_LIST_TITLES: [part: keyof LicenseLists, title: string][] = [
  ["website", "Website, also shown in the apps"],
  ["android", "Android app"],
  ["ios", "iOS app"],
  ["server", "Server"],
];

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
  licenseLists,
}: LegalContentProps & { licenseLists: LicenseLists }) {
  return (
    <>
      <LegalParagraph>
        Curolia is built with open source software. Below are the sources of the
        map data, and the packages and fonts that the website, the Android and
        iOS apps and our server code use, with their licenses.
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

      <LegalSection title="Packages and fonts">
        {LICENSE_LIST_TITLES.map(([part, title]) => (
          <details key={part} className={styles.legalDetails}>
            <summary className={styles.legalSummary}>{title}</summary>
            <div className={styles.legalDetailsPanel}>{licenseLists[part]}</div>
          </details>
        ))}
        <LegalParagraph>
          A few of Google&apos;s libraries in the Android app are not open
          source; they come under the Android SDK License. The{" "}
          <a
            className={styles.legalInlineLink}
            href="https://curolia.com/licenses.txt"
            target="_blank"
            rel="noopener noreferrer"
          >
            full license texts
          </a>{" "}
          are in one file.
        </LegalParagraph>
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
