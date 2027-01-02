import type * as React from "react";
import { Link } from "react-router-dom";

import { siteContent } from "../content/site-content";
import { MarketingLayout } from "../shell/marketing-shell";
import signInHref from "../styles/landing-sign-in.css?url";
import landingStyles from "../styles/landing.module.css";
import { BrandMark, ContourPhoto, Print } from "./landing-sections";
import { useOriginTheme } from "./landing-theme";

/**
 * The page around a sign in form: the map, the logo, and a photo beside the
 * form where there is room. The form itself is the app's. Someone who comes
 * from a landing page with a look of its own sees that look here too.
 */
export function SignInShell({
  children,
  logoSrc = "/icon.png",
}: {
  children: React.ReactNode;
  logoSrc?: string;
}) {
  const { title, photo, print } = siteContent.signIn;
  return (
    <MarketingLayout theme={useOriginTheme()}>
      <link rel="stylesheet" href={signInHref} precedence="default" />
      <header className={landingStyles.header}>
        <Link to="/" className={landingStyles.brand}>
          <BrandMark logoSrc={logoSrc} />
          Curolia
        </Link>
      </header>
      <main className="lx-sign-in">
        <div className="lx-sign-in-side">
          <p className="lx-sign-in-title">{title}</p>
          <ContourPhoto image={photo} shape="hero" eager />
          {print?.src ? (
            <div className="lx-sign-in-print">
              <Print print={print} index={0} />
            </div>
          ) : null}
        </div>
        <div className="lx-sign-in-form">{children}</div>
      </main>
    </MarketingLayout>
  );
}
