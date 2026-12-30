/**
 * Everything the landing page says and shows.
 *
 * To change a text, edit it here. To change a photo, put the new file in
 * `src/assets/landing/`, import it below and use it in place of the old one
 * (keep photos under about 300 KB; 1400 px wide is plenty). The sections are
 * shown in the order they are listed, with the text alternating between the
 * right and the left side.
 */
import campfire from "../assets/landing/campfire.jpg";
import heroValley from "../assets/landing/hero-valley.jpg";
import hokitikaGorge from "../assets/landing/hokitika-gorge.jpg";
import komodoDragon from "../assets/landing/komodo-dragon.jpg";
import labuanBajoHarbour from "../assets/landing/labuan-bajo-harbour.jpg";
import lupins from "../assets/landing/lupins.jpg";
import mundukLeaf from "../assets/landing/munduk-leaf.jpg";
import mundukRicefield from "../assets/landing/munduk-ricefield.jpg";
import padar from "../assets/landing/padar.jpg";
import screenBlog from "../assets/landing/screen-blog.jpg";
import screenFood from "../assets/landing/screen-food.jpg";
import screenMap from "../assets/landing/screen-map.jpg";
import screenPin from "../assets/landing/screen-pin.jpg";
import screenSharing from "../assets/landing/screen-sharing.jpg";
import tsavoElephant from "../assets/landing/tsavo-elephant.jpg";
import tsavoLion from "../assets/landing/tsavo-lion.jpg";
import tsavoSafari from "../assets/landing/tsavo-safari.jpg";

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
  screenshot: LandingImage & { fade?: boolean };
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

export type LandingSection = LandingFeature | LandingStory;

export const landingContent = {
  header: {
    links: [
      { label: "Plugins", to: "/plugins-overview" },
      { label: "Open source", to: "/open-source" },
      { label: "Log in", to: "/login" },
    ] satisfies LandingLink[],
    action: { label: "Start your map", to: "/signup" },
  },

  hero: {
    title: "Remember every place you go.",
    lead: "Curolia is a journal that lives on a map. Pin the places you visit, add photos and a few lines, and keep the trip for good.",
    action: { label: "Start your own map", to: "/signup" },
    secondaryAction: { label: "Read our stories", to: "#stories" },
    note: "Free to start. Open source. Private until you publish.",
    photo: {
      src: heroValley,
      alt: "A braided river in a green valley below snowy mountains",
    },
    photoLabel: "South Island, New Zealand",
    print: {
      src: lupins,
      alt: "Purple lupins in front of a lake",
      caption: "Lupins at Lake Tekapo",
    } satisfies LandingPrint,
    pin: {
      src: hokitikaGorge,
      alt: "Turquoise water between the rocks of a gorge",
      label: "Hokitika Gorge",
      detail: "42.72° S, 170.97° E",
    },
  },

  sections: [
    {
      kind: "feature",
      id: "the-map",
      label: "The map",
      title: "Drop a pin where it happened.",
      text: "Open the map, tap the spot and add what you want to remember. Your pins line up into a route, in the order you travelled.",
      screenshot: {
        src: screenMap,
        alt: "A map of Switzerland with photo pins joined by a route",
      },
      plugins: {
        label: "Bring in what you already have",
        ids: ["google-maps", "polarsteps"],
      },
    },
    {
      kind: "story",
      id: "stories",
      when: "2 to 6 August 2023, Tsavo, Kenya",
      title: "Safari on the savannah",
      paragraphs: [
        "Our eldest has turned 7 and as a surprise we are going on... safari! Our guide takes us along in his Toyota Hiace and we see very, very many elephants.",
        "Not much later a herd of grumpy elephants blocks the road, and when mother elephant starts trumpeting and comes walking towards us, we have to get out of there in reverse.",
      ],
      source: "from our travel blog",
      prints: [
        {
          src: tsavoElephant,
          alt: "A red-dusted elephant with long tusks",
          caption: "Mother elephant",
        },
        {
          src: tsavoLion,
          alt: "A lion standing next to a tree on red earth",
          caption: "One of three, under a tree",
        },
        {
          src: tsavoSafari,
          alt: "Looking out over the savannah from an open safari van",
          caption: "Up before dawn",
        },
      ],
    },
    {
      kind: "feature",
      id: "the-pin",
      label: "The pin",
      title: "Everything about a place, on its pin.",
      text: "Each place becomes a page of its own, not just a dot.",
      screenshot: {
        src: screenPin,
        alt: "A pin called Above the clouds with a date, a note and two photos",
      },
      points: [
        {
          symbol: "photo",
          title: "Photos",
          text: "As many as the place deserves, with one on the map.",
        },
        {
          symbol: "notes",
          title: "Notes, tags and links",
          text: "A few lines, a date, and whatever helps you find it again.",
        },
        {
          symbol: "route",
          title: "The day itself",
          text: "The weather you had and the music that played.",
        },
      ],
      plugins: {
        label: "Fills in from",
        ids: ["google-photos", "weather", "spotify"],
      },
    },
    {
      kind: "story",
      id: "story-labuan-bajo",
      when: "20 to 30 October 2023, Labuan Bajo, Indonesia",
      title: "Dragon island",
      paragraphs: [
        "The island where we arrive after 7 hours on a sweltering ferry is called Flores, but everything here revolves around the islands off the coast: Rinca, Padar and Komodo. Known for… you guessed it.",
        "The guides on Komodo Island carry a stick, in case the “dragons” mistake us for a goat.",
      ],
      source: "from our travel blog",
      prints: [
        {
          src: komodoDragon,
          alt: "A Komodo dragon lying in the sand",
          caption: "Dozing under the pier",
        },
        {
          src: padar,
          alt: "The bays of Padar island seen from the top",
          caption: "Padar, from the top",
        },
      ],
      backdrop: {
        src: labuanBajoHarbour,
        alt: "Sunset over the harbour of Labuan Bajo",
      },
    },
    {
      kind: "feature",
      id: "the-story",
      label: "The story",
      title: "Turn a trip into a blog, or a gallery.",
      text: "Publish any map and readers follow your route pin by pin. The same pins also make a photo gallery, so you choose how to look back.",
      screenshot: {
        src: screenBlog,
        alt: "A blog entry called Camp above the lake with a sunset photo",
      },
      plugins: { label: "Readers can answer", ids: ["comments", "reactions"] },
    },
    {
      kind: "story",
      id: "story-munduk",
      when: "3 to 6 October 2023, Munduk, Indonesia",
      title: "Out walking",
      paragraphs: [
        "Whoopsie, we set off well prepared, but we did forget our raincoats. Forgot that it rains here in the rainforest! We manage the rain with the help of a giant leaf and by sheltering under a gigantic tree.",
        "Here on the road we have a few rules, and one of them is from an aunt in Australia: you get what you get and you don’t get upset. We say it often and it works.",
      ],
      source: "from our travel blog",
      prints: [
        {
          src: mundukLeaf,
          alt: "Walking down a jungle path under a giant leaf",
          caption: "The giant leaf",
          shape: "portrait",
        },
        {
          src: mundukRicefield,
          alt: "A rice field with a small temple under a cloudy sky",
          caption: "Munduk, between showers",
        },
      ],
    },
    {
      kind: "feature",
      id: "your-maps",
      label: "Your maps",
      title: "Private until you say otherwise.",
      text: "Maps start private. Invite the people who were there, or publish when you want others to follow along. Keep a separate map for every trip.",
      screenshot: {
        src: screenSharing,
        alt: "The choice between a public, unlisted and private map",
        fade: true,
      },
    },
    {
      kind: "feature",
      id: "food",
      label: "Not only for trips",
      title: "Every good meal has an address too.",
      text: "A food map works the same way: one pin per table, a photo of the plate and a note on what to order. Tag pins as food, coffee or market, and show only what you are hungry for.",
      screenshot: {
        src: screenFood,
        alt: "A pin called Dinner in Lucerne with a photo of a plate and a Food tag",
      },
      link: { label: "See Curolia for food maps", to: "/for/food" },
    },
  ] satisfies LandingSection[] as LandingSection[],

  explorers: {
    title: "Built for many kinds of explorers",
    items: [
      {
        title: "Travel blogs",
        text: "Publish your route as a map readers can explore.",
        color: "#2563EB",
        to: "/for/travel",
      },
      {
        title: "Families",
        text: "Playgrounds, paths and the places the kids ask for again.",
        color: "#DB2777",
        to: "/for/families",
      },
      {
        title: "Hikers and clubs",
        text: "Trailheads, camps and conditions on one map.",
        color: "#2E8B62",
        to: "/for/hiking",
      },
      {
        title: "Van life",
        text: "Every overnight, pull-off and repair shop.",
        color: "#7C3AED",
        to: "/for/vanlife",
      },
      {
        title: "Food",
        text: "Map every bite, from street food to fine dining.",
        color: "#E8731C",
        to: "/for/food",
      },
      {
        title: "Geocaching",
        text: "Finds, events and mystery caches, shared with the crew.",
        color: "#0D9488",
        to: "/for/geocaching",
      },
      {
        title: "Heritage walks",
        text: "Guide visitors through the stories in your streets.",
        color: "#B4530F",
        to: "/for/heritage",
      },
      {
        title: "Events",
        text: "Map the venue before the gates open.",
        color: "#E0A93B",
        to: "/for/events",
      },
    ],
  },

  closing: {
    photo: {
      src: campfire,
      alt: "Sitting by a campfire on a lake shore at sunset",
    },
    photoCaption: "Last light, fire going",
    openSource: {
      title: ["Built in the open.", "Kept private."],
      text: "Curolia is open source. Browse the code, open an issue or write a plugin. Your data is stored in the European Union. We never sell it, track you for ads or train AI on it.",
      links: [
        { label: "Open source at Curolia", to: "/open-source" },
        { label: "API for developers", to: "/developers" },
      ] satisfies LandingLink[],
    },
    cta: {
      title: "Where will your first pin go?",
      text: "Create a free account and start pinning. Your first map is private.",
      action: { label: "Start your own map", to: "/signup" },
    },
  },

  footer: {
    tagline:
      "A journal that lives on a map. Open source, hosted in the European Union.",
    note: "Photos and stories from our own trips.",
    columns: [
      {
        title: "Curolia",
        links: [
          { label: "Plugins", to: "/plugins-overview" },
          { label: "Log in", to: "/login" },
          { label: "Sign up", to: "/signup" },
        ],
      },
      {
        title: "Made for",
        links: [
          { label: "Travel blogs", to: "/for/travel" },
          { label: "Families", to: "/for/families" },
          { label: "Hikers and clubs", to: "/for/hiking" },
          { label: "Food", to: "/for/food" },
        ],
      },
      {
        title: "Build",
        links: [
          { label: "Developers and API", to: "/developers" },
          { label: "Open source", to: "/open-source" },
        ],
      },
      {
        title: "Small print",
        links: [
          { label: "Privacy", to: "/privacy" },
          { label: "Terms", to: "/terms" },
          { label: "Licenses", to: "/licenses" },
          { label: "Contact", to: "/contact" },
        ],
      },
    ] satisfies { title: string; links: LandingLink[] }[],
  },
};
