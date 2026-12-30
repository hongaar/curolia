import * as React from "react";

import type {
  LandingPageFile,
  SiteContent,
  StoryContent,
} from "../content/landing-types";
import {
  siteContent,
  withMediaUrls,
  withStories,
} from "../content/site-content";
import type { ContactPage, TextPage } from "../content/text-pages";
import { LandingPage, LandingStoryPage } from "../pages/landing-page";
import { ContactPageContent, TextPageContent } from "../pages/text-pages";
import {
  currentDraft,
  subscribeToDraft,
  type PreviewDraft,
} from "./live-preview";

/** Keeps the last page that could be drawn while a draft is half filled in. */
class DraftBoundary extends React.Component<
  { draft: PreviewDraft; children: React.ReactNode },
  { failed: PreviewDraft | null }
> {
  state: { failed: PreviewDraft | null } = { failed: null };

  static getDerivedStateFromError() {
    return null;
  }

  componentDidCatch() {
    this.setState({ failed: this.props.draft });
  }

  render() {
    if (this.state.failed === this.props.draft) {
      return <p role="status">Fill in the missing fields to see the page.</p>;
    }
    return this.props.children;
  }
}

function DraftPage({ draft }: { draft: PreviewDraft }) {
  const data = withMediaUrls(draft.data);
  if (draft.collection === "pages") {
    return <LandingPage page={withStories(data as LandingPageFile)} />;
  }
  if (draft.collection === "stories") {
    return <LandingStoryPage story={data as StoryContent} />;
  }
  if (draft.collection === "texts") {
    return draft.file === "contact" ? (
      <ContactPageContent page={data as ContactPage} />
    ) : (
      <TextPageContent page={data as TextPage} />
    );
  }
  if (draft.collection === "site" && draft.file === "site") {
    return <LandingPage site={data as SiteContent} />;
  }
  return <LandingPage site={siteContent} />;
}

/**
 * The page the editor at `/admin` shows next to its form. It draws the entry
 * being edited with the same components as the public site.
 */
export function CmsPreview() {
  const draft = React.useSyncExternalStore(subscribeToDraft, currentDraft);

  if (!draft) return null;
  return (
    <DraftBoundary draft={draft}>
      <DraftPage draft={draft} />
    </DraftBoundary>
  );
}
