import { Capacitor } from "@capacitor/core";

/** How old a known position may be, and how long to wait for a new one. */
export const LOCATE_MAX_AGE_MS = 30_000;
export const LOCATE_TIMEOUT_MS = 12_000;

/** On native shells, ensure OS location permission before WebView geolocation. */
export async function ensureNativeLocationPermission(): Promise<boolean> {
  if (!Capacitor.isNativePlatform()) return true;

  // The plugin fetches its large location button as soon as it is imported, so
  // keep it out of the website.
  const { Geolocation } = await import("@capacitor/geolocation");
  const status = await Geolocation.checkPermissions();
  if (status.location === "granted") return true;

  const requested = await Geolocation.requestPermissions();
  // Android lets people allow only their approximate location.
  return (
    requested.location === "granted" || requested.coarseLocation === "granted"
  );
}

/**
 * `own`: our button asks for permission. `system`: Android 17 and later, where
 * the app only gets precise location through the button that Android draws.
 */
export type LocateButtonKind = "own" | "system";

/** Known without asking the device, or null when `loadLocateButtonKind` must. */
export function initialLocateButtonKind(): LocateButtonKind | null {
  return Capacitor.getPlatform() === "android" ? null : "own";
}

export async function loadLocateButtonKind(): Promise<LocateButtonKind> {
  try {
    // Importing the plugin also defines <os-location-button>.
    const { Geolocation } = await import("@capacitor/geolocation");
    const { state } = await Geolocation.getLocationButtonState();
    return state === "system" ? "system" : "own";
  } catch {
    return "own";
  }
}

/** Message for an error code from Android's location button. */
export function locationButtonErrorMessage(code: string | undefined): string {
  switch (code) {
    case "OS-PLUG-GLOC-0003":
      return "Location permission denied.";
    case "OS-PLUG-GLOC-0007":
    case "OS-PLUG-GLOC-0009":
    case "OS-PLUG-GLOC-0017":
      return "Turn on location on your device and try again.";
    case "OS-PLUG-GLOC-0010":
      return "Location request timed out.";
    default:
      return "Could not get your location.";
  }
}
