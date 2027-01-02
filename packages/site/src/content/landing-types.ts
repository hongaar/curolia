/**
 * The shape of the files in `content/`, which the editor at `/admin` writes.
 * When a field changes here, change it in `apps/web/public/admin/config.yml` too.
 */

/** Plugins that can be named under a feature. Add the icon in `landing-plugins-row.tsx` when adding one. */
export type LandingPluginId =
  | "google-maps"
  | "polarsteps"
  | "google-photos"
  | "weather"
  | "spotify"
  | "comments"
  | "reactions";

export type LandingImage = { src: string; alt: string };

export type LandingLink = { label: string; to: string };

/** A photo shown as a tilted print with a handwritten caption. */
export type LandingPrint = LandingImage & {
  caption: string;
  shape?: "landscape" | "portrait";
};

export type LandingFeature = {
  kind: "feature";
  id: string;
  /** Small line above the title. */
  label: string;
  title: string;
  text: string;
  /** A cropped part of the app. */
  screenshot: LandingImage & {
    fade?: boolean;
    /** The same picture from the app in dark mode, for the dark page. */
    darkSrc?: string;
  };
  /** Short rows; when present the text is shown as a card. */
  points?: {
    symbol: "photo" | "notes" | "route";
    title: string;
    text: string;
  }[];
  plugins?: { label: string; ids: LandingPluginId[] };
  link?: LandingLink;
};

export type LandingStory = {
  kind: "story";
  id: string;
  /** Handwritten line above the title: when and where. */
  when: string;
  title: string;
  paragraphs: string[];
  /** Small handwritten note after the text. */
  source?: string;
  link?: LandingLink;
  prints: LandingPrint[];
  /** A full-width photo behind the story. */
  backdrop?: LandingImage;
};

/** One file in `content/stories/`: a story, written by hand or pulled from a pin. */
export type StoryContent = Omit<LandingStory, "kind" | "id"> & {
  /** Address of the pin the story was pulled from. */
  pin?: string;
  /** The whole story in Markdown, for its own page. Pages show `paragraphs`. */
  body?: string;
  /** The large photo on the story's own page; the first print when left out. */
  photo?: LandingImage;
};

/** A place on a page for a story, named by its file in `content/stories/`. */
export type LandingStoryRef = { kind: "story"; id: string; story: string };

/** Stops along a dotted route, for things that happen in order. */
export type LandingSteps = {
  kind: "steps";
  id: string;
  /** Small line above the title. */
  label?: string;
  title: string;
  steps: { title: string; text: string; print?: LandingPrint }[];
};

/** A card that lists where existing places and photos can come from. */
export type LandingSources = {
  kind: "sources";
  id: string;
  title: string;
  text?: string;
  items: { plugin: LandingPluginId; text: string }[];
};

export type LandingSection =
  LandingFeature | LandingStory | LandingSteps | LandingSources;

/** A page as it is saved: its stories are named, not written out. */
export type LandingPageFile = Omit<LandingPageContent, "sections"> & {
  sections: (
    LandingFeature | LandingStoryRef | LandingSteps | LandingSources
  )[];
};

export type LandingHero = {
  title: string;
  lead: string;
  action: LandingLink;
  secondaryAction?: LandingLink;
  note?: string;
  /** The large photo, cut to the shape of a contour line. */
  photo: LandingImage;
  photoLabel?: string;
  print?: LandingPrint;
  pin?: LandingImage & { label: string; detail: string };
};

export type LandingExplorers = {
  title: string;
  items: { title: string; text: string; color: string; to: string }[];
};

export type LandingClosing = {
  photo: LandingImage;
  photoCaption?: string;
  openSource: { title: string[]; text: string; links: LandingLink[] };
  cta: { title: string; text: string; action: LandingLink };
};

/** A page from `content/pages/`, with its stories filled in. */
export type LandingPageContent = {
  /** Name in the editor and the browser tab. */
  title: string;
  /** Address of the page, such as `/` or `/for/travel`. */
  path: string;
  /** Colours of the page: the green map, or the logo's gold and orange. */
  theme?: "map" | "table" | "coast" | "archive" | "night";
  hero: LandingHero;
  /** Shown in this order, with the text alternating between right and left. */
  sections: LandingSection[];
  explorers?: LandingExplorers;
  /** Parts of the end of the page that differ from the shared one. */
  closing?: Partial<LandingClosing>;
};

/** Someone from Unsplash whose photos we use. */
export type PhotoCredit = {
  name: string;
  /** Address of their page on Unsplash. */
  profile: string;
  /** Files with their photos, also pictures of the app that show one. */
  photos: string[];
};

/** `content/site.json`: what every page shares. */
export type SiteContent = {
  header: { links: LandingLink[]; action: LandingLink };
  footer: {
    tagline: string;
    note?: string;
    columns: { title: string; links: LandingLink[] }[];
  };
  /** The end of every page; a page can replace parts of it. */
  closing: LandingClosing;
  /** What stands beside the form on the sign in and sign up pages. */
  signIn: { title: string; photo: LandingImage; print?: LandingPrint };
  /** Named in the footer of each page that shows one of their photos. */
  photoCredits?: PhotoCredit[];
};
