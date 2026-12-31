import type * as React from "react";
import { Link } from "react-router-dom";

import { cn } from "@curolia/ui/lib/utils";
import { buttonClassName } from "@curolia/ui/button";
import { siteContent } from "../content/site-content";
import { LandingFooter, LandingHeader } from "../pages/landing-sections";
import landingStyles from "../styles/landing.module.css";
import styles from "../styles/site.module.css";

export function MarketingButtonLink({
  to,
  children,
  variant = "default",
  size = "default",
  rounded = false,
  className,
}: {
  to: string;
  children: React.ReactNode;
  variant?: "default" | "outline" | "secondary" | "ghost" | "accent";
  size?: "default" | "sm" | "lg";
  rounded?: boolean;
  className?: string;
}) {
  return (
    <Link
      to={to}
      className={buttonClassName({
        variant,
        size,
        rounded,
        className: cn(styles.buttonLink, className),
      })}
    >
      {children}
    </Link>
  );
}

/** The contour map every static page sits on, as on the landing pages. */
export function MarketingLayout({ children }: { children: React.ReactNode }) {
  return <div className={cn(landingStyles.page, styles.page)}>{children}</div>;
}

export function MarketingHeader({
  logoSrc = "/icon.png",
}: {
  logoSrc?: string;
}) {
  return <LandingHeader logoSrc={logoSrc} header={siteContent.header} />;
}

export function MarketingFooter() {
  return (
    <div className={cn(landingStyles.night, styles.footer)}>
      <LandingFooter footer={siteContent.footer} />
    </div>
  );
}

export function MarketingDocumentPage({
  title,
  logoSrc = "/icon.png",
  children,
}: {
  title: string;
  logoSrc?: string;
  children: React.ReactNode;
}) {
  return (
    <MarketingLayout>
      <MarketingHeader logoSrc={logoSrc} />
      <main className={styles.legalPage}>
        <article className={styles.legalPanel}>
          <h1 className={styles.legalTitle}>{title}</h1>
          <div className={styles.legalBody}>{children}</div>
        </article>
      </main>
      <MarketingFooter />
    </MarketingLayout>
  );
}
