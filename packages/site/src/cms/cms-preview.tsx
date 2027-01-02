import {
  SegmentedSwitcher,
  SegmentedSwitcherLink,
} from "@curolia/ui/segmented-switcher";
import * as React from "react";
import { useLocation } from "react-router-dom";

import type {
  LandingPageFile,
  SiteContent,
  StoryContent,
} from "../content/landing-types";
import {
  siteContent,
  storyLink,
  withMediaUrls,
  withStories,
} from "../content/site-content";
import type { ContactPage, TextPage } from "../content/text-pages";
import { LandingPage, LandingStoryPage } from "../pages/landing-page";
import { StoryArticle } from "../pages/story-page";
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

/**
 * A story in both places it is shown: on a landing page and on its own page.
 * The address inside the frame says which, so that "Read the whole story" on
 * the short form opens the full page here too.
 */
function DraftStory({ story, name }: { story: StoryContent; name?: string }) {
  const full = useLocation().pathname.startsWith("/stories");

  React.useEffect(() => {
    window.scrollTo(0, 0);
  }, [full]);

  return (
    <>
      {full ? (
        // Its links lead to the site itself, which would replace the preview.
        <div
          onClickCapture={(event) => {
            if ((event.target as Element).closest("a")) event.preventDefault();
          }}
        >
          <StoryArticle name={name} story={story} />
        </div>
      ) : (
        <LandingStoryPage
          story={{ ...story, link: storyLink(name ?? "new", story) }}
        />
      )}
      <div style={SWITCH_STYLE}>
        <SegmentedSwitcher aria-label="Preview">
          <SegmentedSwitcherLink to="/" end>
            Landing page
          </SegmentedSwitcherLink>
          <SegmentedSwitcherLink to="/stories">Full page</SegmentedSwitcherLink>
        </SegmentedSwitcher>
      </div>
    </>
  );
}

const SWITCH_STYLE: React.CSSProperties = {
  position: "fixed",
  bottom: "1rem",
  left: "50%",
  zIndex: 10,
  transform: "translateX(-50%)",
};

function DraftPage({ draft }: { draft: PreviewDraft }) {
  const data = withMediaUrls(draft.data);
  if (draft.collection === "pages") {
    return <LandingPage page={withStories(data as LandingPageFile)} />;
  }
  if (draft.collection === "stories") {
    return <DraftStory story={data as StoryContent} name={draft.slug} />;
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
