import {
  audiencePaths,
  campaigns,
  contactPage,
  landingPageAt,
  openSourcePage,
  privacyPage,
  termsPage,
  type ContactPage,
  type TextPage,
} from "@curolia/site/content";
import {
  AudiencePage,
  ContactPageContent,
  LandingPage,
  OpenSourceLicensesPageContent,
  OpenSourceMindsetPageContent,
  PluginsOverviewPageContent,
  PrivacyPolicyPageContent,
  TermsPageContent,
} from "@curolia/site/pages";
import type { ReactElement } from "react";

import { DevelopersPage } from "@/pages/developers-page";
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

const STATIC_META: Record<Exclude<StaticSsrRouteId, "campaign">, PageMeta> = {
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
  campaignId?: string,
): PageMeta {
  if (id === "campaign") {
    const page = landingPageAt(`/for/${campaignId}`);
    if (page) {
      return {
        title: `${page.hero.title.replace(/\.$/, "")} — ${SITE_NAME}`,
        description: page.hero.lead,
        imageUrl: absoluteUrl(SITE_ORIGIN, page.hero.photo.src),
        imageAlt: page.hero.photo.alt,
      };
    }
    const campaign = campaigns.find((entry) => entry.id === campaignId);
    if (!campaign) {
      return {
        title: DEFAULT_TITLE,
        description: DEFAULT_DESCRIPTION,
        robots: "noindex",
      };
    }
    return {
      title: `${campaign.title} — ${SITE_NAME}`,
      description: campaign.lead,
      imageUrl: campaign.heroImage.src.replace(/\?w=\d+/, "?w=1200&h=630"),
      imageAlt: campaign.heroImage.alt,
    };
  }
  return STATIC_META[id];
}

export function renderStaticPage(
  id: StaticSsrRouteId,
  campaignId?: string,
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
      return <OpenSourceLicensesPageContent />;
    case "developers":
      return <DevelopersPage />;
    case "campaign": {
      return campaignId && audiencePaths.includes(`/for/${campaignId}`) ? (
        <AudiencePage id={campaignId} />
      ) : null;
    }
    default:
      return null;
  }
}
