import { Capacitor } from "@capacitor/core";

/**
 * A passkey belongs to the website's domain. The iOS app runs the web app on `localhost`, where
 * the site's passkeys do not work, so it does not offer them. The Android app has its own code
 * with the same words (`session/Passkeys.kt`).
 */
export function passkeysAvailable(): boolean {
  return (
    !Capacitor.isNativePlatform() &&
    typeof window !== "undefined" &&
    "PublicKeyCredential" in window
  );
}

const messages: Record<string, string> = {
  ERROR_AUTHENTICATOR_PREVIOUSLY_REGISTERED:
    "This device already has a passkey for your account.",
  webauthn_credential_exists:
    "This device already has a passkey for your account.",
  webauthn_credential_not_found:
    "This passkey no longer belongs to a Curolia account. Sign in with your password instead.",
  too_many_passkeys:
    "You have reached the maximum number of passkeys. Remove one first.",
  email_not_confirmed: "Confirm your email address first.",
};

const fallbacks = {
  signIn:
    "We couldn't sign you in with a passkey. Try again or use your password.",
  add: "We couldn't add a passkey. Please try again.",
};

/** What to tell the person, or `null` when they closed the browser's passkey window themselves. */
export function passkeyErrorMessage(
  error: Error & { code?: string },
  action: keyof typeof fallbacks,
): string | null {
  // The browser reports "cancelled" and "timed out" alike, as NotAllowedError.
  if (
    error.code === "ERROR_CEREMONY_ABORTED" ||
    error.name === "NotAllowedError"
  ) {
    return null;
  }
  return messages[error.code ?? ""] ?? fallbacks[action];
}
