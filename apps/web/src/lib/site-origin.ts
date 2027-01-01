import { Capacitor } from "@capacitor/core";

/**
 * The website's address, for links that people share. In the apps the page itself runs on an
 * address of the phone (`https://localhost`), so they use the website that shows the same
 * database: curolia.com, or `VITE_SITE_ORIGIN` for the testing app.
 */
export function siteOrigin(
  native: boolean = Capacitor.isNativePlatform(),
): string {
  if (!native) return window.location.origin;
  return import.meta.env.VITE_SITE_ORIGIN || "https://curolia.com";
}
