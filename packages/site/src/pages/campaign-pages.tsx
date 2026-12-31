import { landingPageAt } from "../content/site-content";
import { LandingPage } from "./landing-page";

/** The page for one kind of visitor at `/for/<id>`, or null when there is none. */
export function AudiencePage({ id }: { id: string }) {
  const page = landingPageAt(`/for/${id}`);
  return page ? <LandingPage page={page} /> : null;
}
