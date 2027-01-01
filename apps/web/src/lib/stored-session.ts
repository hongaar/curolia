import { Capacitor } from "@capacitor/core";

const SESSION_KEY_RE = /^sb-.+-auth-token$/;
const AUTH_CALLBACK_RE = /[?#&](access_token|code|error|token_hash)=/;

/**
 * Whether this visit may turn out to be signed in, known before Supabase has
 * restored the session: a saved session, or a return from an auth email/OAuth.
 * The Android app keeps the session in native code (`native-session-storage.ts`), which can't
 * be asked at once, so there it always may.
 */
export function mayHaveSession(
  platform: string = Capacitor.getPlatform(),
): boolean {
  if (platform === "android") return true;
  // The server renders public pages for guests.
  if (typeof window === "undefined") return false;
  try {
    const { search, hash } = window.location;
    if (AUTH_CALLBACK_RE.test(search) || AUTH_CALLBACK_RE.test(hash)) {
      return true;
    }
    return Object.keys(window.localStorage).some((key) =>
      SESSION_KEY_RE.test(key),
    );
  } catch {
    return true;
  }
}
