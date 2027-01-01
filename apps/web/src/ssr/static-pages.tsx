import {
  audiencePaths,
  contactPage,
  landingPageAt,
  storyAt,
  storyPaths,
  openSourcePage,
  privacyPage,
  termsPage,
  type ContactPage,
  type TextPage,
} from "@curolia/site/content";
import {
  AudiencePage,
  StoryPage,
  ContactPageContent,
  LandingPage,
  OpenSourceMindsetPageContent,
  PluginsOverviewPageContent,
  PrivacyPolicyPageContent,
  TermsPageContent,
} from "@curolia/site/pages";
import type { ReactElement } from "react";

import { DevelopersPage } from "@/pages/developers-page";
import { OpenSourceLicensesPage } from "@/pages/open-source-licenses-page";
import type { PageMeta } from "@/ssr/render-document";
import type { StaticSsrRouteId } from "@/ssr/routes";
import {
  absoluteUrl,
  DEFAULT_DESCRIPTION,
  DEFAULT_OG_IMAGE,
  DEFAULT_TITLE,
  homePageJsonLd,
  SITE_NAME,
  SITE_ORIGIN,
} from "@/ssr/seo";

function textPageMeta(page: TextPage | ContactPage): PageMeta {
  return {
    title: page.browserTitle || `${page.title} — ${SITE_NAME}`,
    description: page.description,
  };
}

const STATIC_META: Record<
  Exclude<StaticSsrRouteId, "campaign" | "story">,
  PageMeta
> = {
  home: {
    title: DEFAULT_TITLE,
    description: DEFAULT_DESCRIPTION,
    imageUrl: DEFAULT_OG_IMAGE,
    imageAlt: "Traveler planning their next stop on a map in Curolia",
    jsonLd: homePageJsonLd(),
  },
  contact: textPageMeta(contactPage),
  privacy: textPageMeta(privacyPage),
  terms: textPageMeta(termsPage),
  openSource: textPageMeta(openSourcePage),
  pluginsOverview: {
    title: "Plugins — Curolia",
    description:
      "Connect Curolia maps to photos, music, calendars, points of interest, routes, and more.",
  },
  licenses: {
    title: "Open Source Licenses — Curolia",
    description: "Open source software used by Curolia.",
  },
  developers: {
    title: "Developers & API — Curolia",
    description:
      "Curolia REST API (alpha) for profiles, maps, pins and plugin data, with API keys and docs.",
  },
};

export function staticPageMeta(
  id: StaticSsrRouteId,
  pageName?: string,
): PageMeta {
  if (id === "campaign") {
    const page = landingPageAt(`/for/${pageName}`);
    if (page) {
      return {
        title: `${page.hero.title.replace(/\.$/, "")} — ${SITE_NAME}`,
        description: page.hero.lead,
        imageUrl: absoluteUrl(SITE_ORIGIN, page.hero.photo.src),
        imageAlt: page.hero.photo.alt,
      };
    }
    return {
      title: DEFAULT_TITLE,
      description: DEFAULT_DESCRIPTION,
      robots: "noindex",
    };
  }
  if (id === "story") {
    const story = pageName ? storyAt(pageName) : undefined;
    if (!story) {
      return {
        title: DEFAULT_TITLE,
        description: DEFAULT_DESCRIPTION,
        robots: "noindex",
      };
    }
    const photo = story.photo?.src ? story.photo : story.prints?.[0];
    return {
      title: `${story.title} — ${SITE_NAME}`,
      description: story.paragraphs?.[0] ?? DEFAULT_DESCRIPTION,
      ...(photo
        ? {
            imageUrl: absoluteUrl(SITE_ORIGIN, photo.src),
            imageAlt: photo.alt,
          }
        : {}),
    };
  }
  return STATIC_META[id];
}

export function renderStaticPage(
  id: StaticSsrRouteId,
  pageName?: string,
): ReactElement | null {
  switch (id) {
    case "home":
      return <LandingPage />;
    case "contact":
      return <ContactPageContent />;
    case "privacy":
      return <PrivacyPolicyPageContent />;
    case "terms":
      return <TermsPageContent />;
    case "openSource":
      return <OpenSourceMindsetPageContent />;
    case "pluginsOverview":
      return <PluginsOverviewPageContent />;
    case "licenses":
      return <OpenSourceLicensesPage />;
    case "developers":
      return <DevelopersPage />;
    case "campaign": {
      return pageName && audiencePaths.includes(`/for/${pageName}`) ? (
        <AudiencePage id={pageName} />
      ) : null;
    }
    case "story": {
      return pageName && storyPaths.includes(`/stories/${pageName}`) ? (
        <StoryPage name={pageName} />
      ) : null;
    }
    default:
      return null;
  }
}
