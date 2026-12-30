import { campaignById } from "../content/campaigns";
import { landingPageAt } from "../content/site-content";
import { CampaignLandingPage } from "./campaign-landing-page";
import { LandingPage } from "./landing-page";

function campaignPage(id: string) {
  // Pages made in the content editor replace the older campaign pages.
  const page = landingPageAt(`/for/${id}`);
  if (page) return <LandingPage page={page} />;

  const campaign = campaignById(id);
  if (!campaign) {
    throw new Error(`Unknown campaign: ${id}`);
  }
  return <CampaignLandingPage campaign={campaign} />;
}

export function TravelLandingPage() {
  return campaignPage("travel");
}

export function FoodLandingPage() {
  return campaignPage("food");
}

export function GeocachingLandingPage() {
  return campaignPage("geocaching");
}

export function FamiliesLandingPage() {
  return campaignPage("families");
}

export function HikingLandingPage() {
  return campaignPage("hiking");
}

export function VanlifeLandingPage() {
  return campaignPage("vanlife");
}

export function HeritageLandingPage() {
  return campaignPage("heritage");
}

export function EventsLandingPage() {
  return campaignPage("events");
}
