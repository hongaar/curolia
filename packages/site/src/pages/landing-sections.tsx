import type * as React from "react";
import { Link } from "react-router-dom";

import {
  landingPlugins,
  LandingPluginsRow,
} from "../components/landing-plugins-row";
import { PhotoCredits } from "../components/photo-credits";
import type {
  LandingClosing as ClosingContent,
  LandingExplorers as ExplorersContent,
  LandingHero as HeroContent,
  SiteContent,
  LandingSection,
  LandingSources,
  LandingSteps,
  LandingFeature,
  LandingImage,
  LandingLink,
  LandingPrint,
  LandingStory,
  PhotoCredit,
} from "../content/landing-types";
import heroGroundUrl from "../assets/terrain/hero-ground.svg";
import { heroGroundBox, terrainShapes } from "../content/terrain-shapes.gen";
import { cn } from "../lib/utils";
import sourcesHref from "../styles/landing-sources.css?url";
import stepsHref from "../styles/landing-steps.css?url";
import styles from "../styles/landing.module.css";
import { useLandingLink } from "./landing-theme";

type Side = "left" | "right";

/** A router link, or a plain anchor for a jump within the page. */
function PageLink({
  to,
  className,
  children,
}: {
  to: string;
  className?: string;
  children: React.ReactNode;
}) {
  const address = useLandingLink(to);
  if (to.startsWith("#")) {
    return (
      <a href={to} className={className}>
        {children}
      </a>
    );
  }
  return (
    <Link to={address} className={className}>
      {children}
    </Link>
  );
}

function ButtonLink({
  link,
  tone = "green",
}: {
  link: LandingLink;
  tone?: "green" | "paper";
}) {
  return (
    <PageLink
      to={link.to}
      className={cn(styles.button, tone === "paper" && styles.buttonPaper)}
    >
      {link.label}
    </PageLink>
  );
}

function TextLink({ link }: { link: LandingLink }) {
  return (
    <PageLink to={link.to} className={styles.textLink}>
      {link.label}
    </PageLink>
  );
}

/** A photo as a tilted print with a handwritten caption. */
export function Print({
  print,
  index,
}: {
  print: LandingPrint;
  index: number;
}) {
  return (
    <figure
      className={cn(
        styles.print,
        print.shape === "portrait" && styles.printPortrait,
        index % 2 === 1 && styles.printTiltRight,
      )}
    >
      <img src={print.src} alt={print.alt} loading="lazy" decoding="async" />
      <figcaption>{print.caption}</figcaption>
    </figure>
  );
}

/**
 * The slope the main photo stands on. Styled here instead of in the
 * stylesheet, which every page of the app loads and which has a size limit.
 * The background is a clearing that hides the page's own map underneath, and
 * the artwork fades out into it at the edges.
 */
const GROUND_STYLE: React.CSSProperties = {
  position: "absolute",
  zIndex: -1,
  ...heroGroundBox,
  aspectRatio: 1,
  background:
    "radial-gradient(closest-side, var(--paper) 60%, transparent 96%)",
  pointerEvents: "none",
};
const GROUND_FADE = "radial-gradient(closest-side, #000 34%, transparent 64%)";
/** A theme can tint the lines; they are drawn in the green of the main map. */
const GROUND_LINES_STYLE: React.CSSProperties = {
  maskImage: GROUND_FADE,
  filter: "var(--ground-filter, none)",
};

/** Where the trail leaves the pin under the main photo. */
const PIN_STYLE: React.CSSProperties = {
  right: "calc(var(--gutter) + 2.5rem)",
  bottom: "clamp(3rem, 7vw, 6.5rem)",
  width: "9rem",
};
const HERO_ROUTE_STYLE: React.CSSProperties = {
  inset: "auto calc(var(--gutter) + 7rem) 0 62%",
  // An svg does not stretch between left and right by itself.
  width: "calc(38% - var(--gutter) - 7rem)",
  height: "clamp(3rem, 7vw, 6.5rem)",
};

/** A photo cut out along a contour line of the map. */
export function ContourPhoto({
  image,
  shape,
  eager = false,
  ground = false,
}: {
  image: LandingImage;
  shape: keyof typeof terrainShapes;
  eager?: boolean;
  /** Draw the slope the photo stands on around it. */
  ground?: boolean;
}) {
  const clipId = `landing-shape-${shape}`;
  const clipPath = `url(#${clipId})`;
  return (
    <div
      className={styles.contourPhoto}
      style={{ aspectRatio: terrainShapes[shape].aspectRatio }}
    >
      <svg width="0" height="0" aria-hidden="true" className={styles.defs}>
        <clipPath id={clipId} clipPathUnits="objectBoundingBox">
          <path d={terrainShapes[shape].path} />
        </clipPath>
      </svg>
      {ground ? (
        <div style={GROUND_STYLE} aria-hidden="true">
          <img
            src={heroGroundUrl}
            alt=""
            style={GROUND_LINES_STYLE}
            decoding="async"
          />
        </div>
      ) : null}
      <div className={styles.contourPhotoCut}>
        <div className={styles.contourPhotoHalo} style={{ clipPath }} />
        <img
          src={image.src}
          alt={image.alt}
          style={{ clipPath }}
          loading={eager ? "eager" : "lazy"}
          decoding="async"
        />
      </div>
    </div>
  );
}

/** The dotted route that wanders from one section to the next. */
function Route({ from }: { from: Side }) {
  return (
    <svg
      className={styles.route}
      viewBox="0 0 100 100"
      preserveAspectRatio="none"
      aria-hidden="true"
    >
      <path
        d={
          from === "right"
            ? "M62 0C62 42 42 58 42 100"
            : "M42 0C42 42 62 58 62 100"
        }
      />
    </svg>
  );
}

/**
 * The logo, with its lighter colors where the page is dark. Both are in the
 * page; the stylesheet shows one.
 */
export function BrandMark({ logoSrc }: { logoSrc: string }) {
  return (
    <>
      <img
        className={styles.markLight}
        src={logoSrc}
        alt=""
        width={36}
        height={36}
        decoding="async"
      />
      <img
        className={styles.markDark}
        src="/logo-dark.svg"
        alt=""
        width={36}
        height={36}
        loading="lazy"
        decoding="async"
      />
    </>
  );
}

export function LandingHeader({
  logoSrc,
  header,
}: {
  logoSrc: string;
  header: SiteContent["header"];
}) {
  const { links, action } = header;
  return (
    <header className={styles.header}>
      <Link to="/" className={styles.brand}>
        <BrandMark logoSrc={logoSrc} />
        Curolia
      </Link>
      <nav className={styles.nav} aria-label="Main">
        {links.map((link) => (
          <PageLink key={link.to} to={link.to} className={styles.navLink}>
            {link.label}
          </PageLink>
        ))}
        <ButtonLink link={action} />
      </nav>
    </header>
  );
}

export function LandingHero({ hero }: { hero: HeroContent }) {
  return (
    <section className={styles.hero} aria-labelledby="landing-hero-title">
      <div className={styles.copy}>
        <h1 id="landing-hero-title" className={styles.heroTitle}>
          {hero.title}
        </h1>
        <p className={styles.lead}>{hero.lead}</p>
        <div className={styles.actions}>
          <ButtonLink link={hero.action} />
          {hero.secondaryAction?.to ? (
            <TextLink link={hero.secondaryAction} />
          ) : null}
        </div>
        {hero.note ? <p className={styles.note}>{hero.note}</p> : null}
      </div>
      <div className={styles.heroVisual}>
        <ContourPhoto image={hero.photo} shape="hero" eager ground />
        {hero.photoLabel ? (
          <p className={styles.placeLabel}>{hero.photoLabel}</p>
        ) : null}
        {hero.print?.src ? (
          <div className={styles.heroPrint}>
            <Print print={hero.print} index={0} />
          </div>
        ) : null}
      </div>
      {hero.pin?.src ? (
        <>
          <div className={styles.pin} style={PIN_STYLE}>
            <img src={hero.pin.src} alt={hero.pin.alt} decoding="async" />
            <p>
              {hero.pin.label}
              <span>{hero.pin.detail}</span>
            </p>
          </div>
          <svg
            className={styles.route}
            style={HERO_ROUTE_STYLE}
            viewBox="0 0 100 100"
            preserveAspectRatio="none"
            aria-hidden="true"
          >
            <path d="M100 0C100 55 0 45 0 100" />
          </svg>
        </>
      ) : null}
    </section>
  );
}

const pointSymbols = {
  photo: (
    <svg viewBox="0 0 44 44" aria-hidden="true">
      <g transform="rotate(-6 22 22)">
        <rect
          x="9"
          y="7"
          width="26"
          height="30"
          fill="#fff"
          stroke="rgba(27,36,64,.3)"
        />
        <rect x="12" y="10" width="20" height="18" fill="#8CC6A0" />
      </g>
    </svg>
  ),
  notes: (
    <svg
      viewBox="0 0 44 44"
      fill="none"
      stroke="#2E8B62"
      strokeWidth="2"
      aria-hidden="true"
    >
      <path d="M6 30c4-14 26-20 32-8" />
      <path d="M11 33c4-10 18-14 24-7" />
      <path d="M17 35c3-5 9-7 13-4" />
    </svg>
  ),
  route: (
    <svg viewBox="0 0 44 44" aria-hidden="true">
      <path
        d="M4 32C14 8 26 36 40 12"
        fill="none"
        stroke="#E8731C"
        strokeWidth="4"
        strokeLinecap="round"
        strokeDasharray="1 9"
      />
    </svg>
  ),
};

function FeatureSection({
  feature,
  side,
}: {
  feature: LandingFeature;
  side: Side;
}) {
  const titleId = `landing-${feature.id}-title`;
  const heading = (
    <>
      <p className={styles.label}>{feature.label}</p>
      <h2 id={titleId} className={styles.featureTitle}>
        {feature.title}
      </h2>
    </>
  );
  const plugins = feature.plugins?.ids?.length ? (
    <LandingPluginsRow
      label={feature.plugins.label}
      ids={feature.plugins.ids}
    />
  ) : null;

  return (
    <section
      id={feature.id}
      className={cn(styles.section, side === "left" && styles.textLeft)}
      aria-labelledby={titleId}
    >
      <Route from={side} />
      <div className={styles.visual}>
        <div
          className={cn(
            styles.screenshot,
            side === "left" && styles.screenshotTiltRight,
          )}
        >
          <img
            src={feature.screenshot.src}
            alt={feature.screenshot.alt}
            className={cn(
              feature.screenshot.fade && styles.fade,
              feature.screenshot.darkSrc && styles.markLight,
            )}
            loading="lazy"
            decoding="async"
          />
          {feature.screenshot.darkSrc ? (
            <img
              src={feature.screenshot.darkSrc}
              alt={feature.screenshot.alt}
              className={cn(
                styles.markDark,
                feature.screenshot.fade && styles.fade,
              )}
              loading="lazy"
              decoding="async"
            />
          ) : null}
        </div>
      </div>
      {feature.points?.length ? (
        <div className={styles.cardColumn}>
          <div className={styles.card}>
            {heading}
            <p className={styles.body}>{feature.text}</p>
            <ul className={styles.points}>
              {feature.points.map((point) => (
                <li key={point.title}>
                  {pointSymbols[point.symbol]}
                  <p>
                    <strong>{point.title}</strong>
                    {point.text}
                  </p>
                </li>
              ))}
            </ul>
          </div>
          {plugins}
        </div>
      ) : (
        <div className={styles.copy}>
          {heading}
          <p className={styles.body}>{feature.text}</p>
          {plugins}
          {feature.link?.to ? <TextLink link={feature.link} /> : null}
        </div>
      )}
    </section>
  );
}

function StoryText({ story }: { story: LandingStory }) {
  return (
    <div className={styles.copy}>
      <p className={styles.when}>{story.when}</p>
      <h2 id={`landing-${story.id}-title`} className={styles.storyTitle}>
        {story.title}
      </h2>
      <blockquote className={styles.excerpt}>
        {story.paragraphs.map((paragraph) => (
          <p key={paragraph}>{paragraph}</p>
        ))}
      </blockquote>
      {story.link?.to || story.source ? (
        <p className={styles.storyMeta}>
          {story.link?.to ? <TextLink link={story.link} /> : null}
          {story.source ? (
            <span className={styles.source}>{story.source}</span>
          ) : null}
        </p>
      ) : null}
    </div>
  );
}

function StorySection({ story, side }: { story: LandingStory; side: Side }) {
  const prints = (
    <div className={styles.prints}>
      {story.prints.map((print, index) => (
        <Print key={`${index}-${print.src}`} print={print} index={index} />
      ))}
    </div>
  );

  if (story.backdrop?.src) {
    return (
      <section
        id={story.id}
        className={styles.backdropStory}
        aria-labelledby={`landing-${story.id}-title`}
      >
        <img
          className={styles.backdrop}
          src={story.backdrop.src}
          alt={story.backdrop.alt}
          loading="lazy"
          decoding="async"
        />
        <div className={cn(styles.section, styles.textLeft)}>
          {prints}
          <StoryText story={story} />
        </div>
      </section>
    );
  }

  return (
    <section
      id={story.id}
      className={cn(
        styles.section,
        styles.story,
        side === "left" && styles.textLeft,
      )}
      aria-labelledby={`landing-${story.id}-title`}
    >
      <Route from={side} />
      {prints}
      <StoryText story={story} />
    </section>
  );
}

/** Loads the styles of one of the sections below; the page waits for them. */
function SectionStyles({ href }: { href: string }) {
  return <link rel="stylesheet" href={href} precedence="default" />;
}

function StepsSection({ section }: { section: LandingSteps }) {
  const titleId = `landing-${section.id}-title`;
  return (
    <section id={section.id} className="lx-steps" aria-labelledby={titleId}>
      <SectionStyles href={stepsHref} />
      <div className="lx-steps-intro">
        {section.label ? <p className={styles.label}>{section.label}</p> : null}
        <h2 id={titleId} className={styles.featureTitle}>
          {section.title}
        </h2>
      </div>
      <ol className="lx-step-list">
        {(section.steps ?? []).map((step, index) => (
          <li key={step.title} className="lx-step">
            <span className="lx-step-mark" aria-hidden="true">
              {index + 1}
            </span>
            <div className="lx-step-text">
              <h3>{step.title}</h3>
              <p>{step.text}</p>
            </div>
            {step.print?.src ? (
              <div className="lx-step-print">
                <Print print={step.print} index={index} />
              </div>
            ) : null}
          </li>
        ))}
      </ol>
    </section>
  );
}

function SourcesSection({ section }: { section: LandingSources }) {
  const titleId = `landing-${section.id}-title`;
  return (
    <section id={section.id} className="lx-sources" aria-labelledby={titleId}>
      <SectionStyles href={sourcesHref} />
      <div className={cn(styles.card, "lx-sources-card")}>
        <h2 id={titleId} className={styles.cardTitle}>
          {section.title}
        </h2>
        {section.text ? <p className={styles.body}>{section.text}</p> : null}
        <ul className="lx-source-list">
          {(section.items ?? []).map((item) => (
            <li key={item.plugin}>
              {landingPlugins[item.plugin]?.icon}
              <p>
                <strong>{landingPlugins[item.plugin]?.name}</strong>
                {item.text}
              </p>
            </li>
          ))}
        </ul>
      </div>
    </section>
  );
}

export function LandingSections({ sections }: { sections: LandingSection[] }) {
  // The text starts on the right and swaps sides with every two-column section.
  let columns = 0;
  return (
    <>
      {sections.map((section) => {
        if (section.kind === "steps") {
          return <StepsSection key={section.id} section={section} />;
        }
        if (section.kind === "sources") {
          return <SourcesSection key={section.id} section={section} />;
        }
        const side: Side = columns++ % 2 === 0 ? "right" : "left";
        return section.kind === "feature" ? (
          <FeatureSection key={section.id} feature={section} side={side} />
        ) : (
          <StorySection key={section.id} story={section} side={side} />
        );
      })}
    </>
  );
}

export function LandingExplorers({
  explorers,
}: {
  explorers: ExplorersContent;
}) {
  return (
    <section
      className={styles.explorers}
      aria-labelledby="landing-explorers-title"
    >
      <div className={styles.card}>
        <h2 id="landing-explorers-title" className={styles.cardTitle}>
          {explorers.title}
        </h2>
        <ul className={styles.explorerList}>
          {explorers.items.map((item) => (
            <li key={item.title}>
              <span
                className={styles.dot}
                style={{ background: item.color }}
                aria-hidden="true"
              />
              <p>
                <PageLink to={item.to}>{item.title}</PageLink>
                {item.text}
              </p>
            </li>
          ))}
        </ul>
      </div>
    </section>
  );
}

/** The links at the foot of a page; it sits on the night map. */
export function LandingFooter({
  footer,
  credits = [],
}: {
  footer: SiteContent["footer"];
  /** Who made the photos on this page that are not our own. */
  credits?: PhotoCredit[];
}) {
  return (
    <footer className={styles.footer}>
      <div className={styles.footerBrand}>
        <p className={styles.brand}>Curolia</p>
        <p>{footer.tagline}</p>
        {footer.note ? <p>{footer.note}</p> : null}
        <PhotoCredits credits={credits} />
      </div>
      <nav className={styles.footerColumns} aria-label="Footer">
        {footer.columns.map((column) => (
          <div key={column.title}>
            <p>{column.title}</p>
            <ul>
              {column.links.map((link) => (
                <li key={link.to}>
                  <PageLink to={link.to}>{link.label}</PageLink>
                </li>
              ))}
            </ul>
          </div>
        ))}
      </nav>
    </footer>
  );
}

export function LandingClosing({
  closing,
  footer,
  credits,
}: {
  closing: ClosingContent;
  footer: SiteContent["footer"];
  credits?: PhotoCredit[];
}) {
  return (
    <div className={styles.night}>
      <section
        className={cn(styles.section, styles.closing)}
        aria-labelledby="landing-cta-title"
      >
        <figure className={styles.closingPhoto}>
          <ContourPhoto image={closing.photo} shape="campfire" />
          {closing.photoCaption ? (
            <figcaption>{closing.photoCaption}</figcaption>
          ) : null}
        </figure>
        <div className={styles.copy}>
          <h2 className={styles.storyTitle}>
            {closing.openSource.title.map((line) => (
              <span key={line}>{line}</span>
            ))}
          </h2>
          <p className={styles.body}>{closing.openSource.text}</p>
          <p className={styles.actions}>
            {closing.openSource.links.map((link) => (
              <TextLink key={link.to} link={link} />
            ))}
          </p>
          <h2 id="landing-cta-title" className={styles.ctaTitle}>
            {closing.cta.title}
          </h2>
          <p className={styles.body}>{closing.cta.text}</p>
          <ButtonLink link={closing.cta.action} tone="paper" />
        </div>
      </section>
      <LandingFooter footer={footer} credits={credits} />
    </div>
  );
}
