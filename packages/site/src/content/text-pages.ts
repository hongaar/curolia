/**
 * The text pages in `content/texts/`: privacy, terms, open source, contact and deleting
 * an account.
 * Edit them at `/admin`, or by hand. Long texts are written in the small part
 * of Markdown that `markdown-text.tsx` draws.
 */
import type { LandingPrint } from "./landing-types";
import { withMediaUrls } from "./site-content";
import contactFile from "../../content/texts/contact.json";
import deleteAccountFile from "../../content/texts/delete-account.json";
import openSourceFile from "../../content/texts/open-source.json";
import privacyFile from "../../content/texts/privacy.json";
import termsFile from "../../content/texts/terms.json";

type PageInfo = {
  /** Heading of the page. */
  title: string;
  /** Title in the browser tab and in search results, when it differs. */
  browserTitle?: string;
  /** Shown by search engines. */
  description: string;
  /** Photos beside the text on wide screens: the first left, the second right. */
  prints?: LandingPrint[];
};

export type TextPage = PageInfo & {
  /** Markdown. */
  body: string;
};

export type ContactPage = PageInfo & {
  lead: string;
  email: string;
  /** Markdown, in small print at the end. */
  note?: string;
};

export const contactPage: ContactPage = withMediaUrls(
  contactFile as ContactPage,
);
export const deleteAccountPage: TextPage = withMediaUrls(
  deleteAccountFile as TextPage,
);
export const openSourcePage: TextPage = withMediaUrls(
  openSourceFile as TextPage,
);
export const privacyPage: TextPage = withMediaUrls(privacyFile as TextPage);
export const termsPage: TextPage = withMediaUrls(termsFile as TextPage);
