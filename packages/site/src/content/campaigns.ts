import type { UnsplashImage } from "./unsplash-images";
import { unsplashImages } from "./unsplash-images";

export type CampaignTheme = {
  id: string;
  path: string;
  /** CSS custom property `--campaign-accent` (oklch hue) */
  accentHue: number;
  eyebrow: string;
  title: string;
  lead: string;
  heroImage: UnsplashImage;
  bullets: string[];
  ctaLabel: string;
  /** Optional second accent for gradients */
  accentHueSecondary?: number;
};

/** Older audience pages, shown until the content editor has a page with the same address. */
export const campaigns: CampaignTheme[] = [
  {
    id: "food",
    path: "/for/food",
    accentHue: 25,
    accentHueSecondary: 55,
    eyebrow: "food bloggers",
    title: "Map every bite, from street food to fine dining",
    lead: "Tag cuisines, link menus, and attach playlists or listening history to the nights that matter. Your readers browse by neighborhood, not just by date.",
    heroImage: unsplashImages.food,
    bullets: [
      "Pins with tags, links, and rich notes",
      "Last.fm or Spotify plugins for atmosphere",
      "Separate maps per city or food tour",
      "Share publicly or keep a personal hit list",
    ],
    ctaLabel: "Map your food finds",
  },
];

export function campaignById(id: string): CampaignTheme | undefined {
  return campaigns.find((c) => c.id === id);
}
