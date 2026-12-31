import { campaignById } from "../content/campaigns";
import { landingPageAt } from "../content/site-content";
import { CampaignLandingPage } from "./campaign-landing-page";
import { LandingPage } from "./landing-page";

/** The page for one kind of visitor at `/for/<id>`, or null when there is none. */
export function AudiencePage({ id }: { id: string }) {
  const page = landingPageAt(`/for/${id}`);
  if (page) return <LandingPage page={page} />;

  const campaign = campaignById(id);
  return campaign ? <CampaignLandingPage campaign={campaign} /> : null;
}
