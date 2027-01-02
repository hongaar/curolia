import type { Meta, StoryObj } from "@storybook/react";
import { MemoryRouter } from "react-router-dom";

import { componentStoryMeta, storyDocs } from "../storybook/docs";
import { AudiencePage } from "./campaign-pages";
import { LandingPage } from "./landing-page";
import { OpenSourceLicensesPageContent } from "./licenses-page";
import { NativeAppLandingPage } from "./native-app-landing-page";
import { PluginsOverviewPageContent } from "./plugins-overview-page";
import {
  ContactPageContent,
  DeleteAccountInfoPageContent,
  OpenSourceMindsetPageContent,
  PrivacyPolicyPageContent,
  TermsPageContent,
} from "./text-pages";

const meta = {
  title: "Site",
  ...componentStoryMeta(
    "Marketing homepage, campaign landings, and public legal pages for signed-out sessions.",
    "Mounted at `/`, `/for/*`, `/contact`, `/privacy`, `/terms`, `/open-source`, `/plugins-overview`, and `/licenses` from apps/web via `@curolia/site/pages`. Preview uses fullscreen layout and the same display font as apps/web.",
  ),
  component: LandingPage,
  parameters: {
    layout: "fullscreen",
  },
  decorators: [
    (Story) => (
      <MemoryRouter>
        <Story />
      </MemoryRouter>
    ),
  ],
} satisfies Meta;

export default meta;
type Story = StoryObj;

export const Home: Story = {
  parameters: storyDocs(
    "Generic marketing landing with audiences, plugins, and sharing options.",
  ),
};

export const NativeApp: Story = {
  parameters: storyDocs(
    "Full-viewport welcome shown to signed-out users in the Capacitor shell.",
  ),
  render: () => <NativeAppLandingPage />,
};

export const CampaignTravel: Story = {
  parameters: storyDocs("Landing page for travel blogs at `/for/travel`."),
  render: () => <AudiencePage id="travel" />,
};

export const CampaignCityTrips: Story = {
  parameters: storyDocs("Landing page for city trips at `/for/city-trips`."),
  render: () => <AudiencePage id="city-trips" />,
};

export const CampaignHiking: Story = {
  parameters: storyDocs("Landing page for hiking at `/for/hiking`."),
  render: () => <AudiencePage id="hiking" />,
};

export const CampaignEvents: Story = {
  parameters: storyDocs(
    "Landing page for festivals and meetups at `/for/events`.",
  ),
  render: () => <AudiencePage id="events" />,
};

export const CampaignCamping: Story = {
  parameters: storyDocs("Landing page for camping at `/for/camping`."),
  render: () => <AudiencePage id="camping" />,
};

export const CampaignHeritage: Story = {
  parameters: storyDocs("Landing page for heritage walks at `/for/heritage`."),
  render: () => <AudiencePage id="heritage" />,
};

export const CampaignFood: Story = {
  parameters: storyDocs("Landing page for food at `/for/food`."),
  render: () => <AudiencePage id="food" />,
};

export const Contact: Story = {
  parameters: storyDocs(
    "Contact page using the shared marketing header and footer.",
  ),
  render: () => <ContactPageContent />,
};

export const Privacy: Story = {
  parameters: storyDocs("Public privacy policy at `/privacy`."),
  render: () => <PrivacyPolicyPageContent />,
};

export const Terms: Story = {
  parameters: storyDocs("Public terms and conditions at `/terms`."),
  render: () => <TermsPageContent />,
};

export const OpenSource: Story = {
  parameters: storyDocs(
    "Open source philosophy and third-party choices at `/open-source`.",
  ),
  render: () => <OpenSourceMindsetPageContent />,
};

export const DeleteAccount: Story = {
  parameters: storyDocs(
    "How to delete an account and what goes with it, at `/delete-account`.",
  ),
  render: () => <DeleteAccountInfoPageContent />,
};

export const Plugins: Story = {
  parameters: storyDocs(
    "Public plugin overview at `/plugins-overview` (linked as Plugins in the footer).",
  ),
  render: () => <PluginsOverviewPageContent />,
};

export const Licenses: Story = {
  parameters: storyDocs(
    "Open source summary at `/licenses`; the lists of packages are injected by the web app.",
  ),
  render: () => (
    <OpenSourceLicensesPageContent
      licenseLists={{
        website: "react@19.3.1",
        android: "com.squareup.okhttp3:okhttp",
        ios: "Capacitor",
        server: "postgres",
      }}
    />
  ),
};
