import { Capacitor } from "@capacitor/core";

/** On native shells, ensure OS location permission before WebView geolocation. */
export async function ensureNativeLocationPermission(): Promise<boolean> {
  if (!Capacitor.isNativePlatform()) return true;

  // The plugin fetches its large location button as soon as it is imported, so
  // keep it out of the website.
  const { Geolocation } = await import("@capacitor/geolocation");
  const status = await Geolocation.checkPermissions();
  if (status.location === "granted") return true;

  const requested = await Geolocation.requestPermissions();
  return requested.location === "granted";
}
