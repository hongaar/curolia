/*
 * When to ask a person to add a passkey: after they signed in with their password, on a device
 * that has passkeys, while their account has none. "Not now" puts the question off for 30 days on
 * this device, and a second "Not now" ends it there. The Android app has the same rules in
 * `session/PasskeyOffer.kt`, so change them together.
 */

const PENDING_KEY = "curolia.passkeyOffer.pending";
const DECLINED_KEY = "curolia.passkeyOffer.declined:";

const ASK_AGAIN_AFTER_MS = 30 * 24 * 60 * 60 * 1000;
const TIMES_ASKED_AT_MOST = 2;

type Declined = { times: number; at: number };

/** Remembers, for this tab, that the person typed their password to get in. */
export function notePasswordSignIn(): void {
  try {
    sessionStorage.setItem(PENDING_KEY, "1");
  } catch {
    /* Without storage nobody is asked. */
  }
}

export function passwordSignInNoted(): boolean {
  try {
    return sessionStorage.getItem(PENDING_KEY) === "1";
  } catch {
    return false;
  }
}

/** The question was answered, or does not apply to this account. */
export function forgetPasswordSignIn(): void {
  try {
    sessionStorage.removeItem(PENDING_KEY);
  } catch {
    /* ignore */
  }
}

function declined(userId: string): Declined | null {
  try {
    const value = JSON.parse(
      localStorage.getItem(DECLINED_KEY + userId) ?? "null",
    ) as Declined | null;
    return value && typeof value.times === "number" ? value : null;
  } catch {
    return null;
  }
}

/** Whether this device may ask the person now. */
export function passkeyOfferDue(userId: string, now = Date.now()): boolean {
  const last = declined(userId);
  if (!last) return true;
  return (
    last.times < TIMES_ASKED_AT_MOST && now - last.at >= ASK_AGAIN_AFTER_MS
  );
}

export function declinePasskeyOffer(userId: string, now = Date.now()): void {
  try {
    const times = (declined(userId)?.times ?? 0) + 1;
    localStorage.setItem(
      DECLINED_KEY + userId,
      JSON.stringify({ times, at: now } satisfies Declined),
    );
  } catch {
    /* ignore */
  }
}
