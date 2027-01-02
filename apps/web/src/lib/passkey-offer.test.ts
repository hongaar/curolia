import { beforeEach, describe, expect, it } from "vitest";

import {
  declinePasskeyOffer,
  forgetPasswordSignIn,
  notePasswordSignIn,
  passkeyOfferDue,
  passwordSignInNoted,
} from "./passkey-offer";

const DAY = 24 * 60 * 60 * 1000;

beforeEach(() => {
  localStorage.clear();
  sessionStorage.clear();
});

describe("passkey offer", () => {
  it("remembers a password sign in until the question is answered", () => {
    expect(passwordSignInNoted()).toBe(false);
    notePasswordSignIn();
    expect(passwordSignInNoted()).toBe(true);
    forgetPasswordSignIn();
    expect(passwordSignInNoted()).toBe(false);
  });

  it("asks again 30 days after the first Not now, and never after the second", () => {
    expect(passkeyOfferDue("u", 0)).toBe(true);
    declinePasskeyOffer("u", 0);
    expect(passkeyOfferDue("u", 29 * DAY)).toBe(false);
    expect(passkeyOfferDue("u", 30 * DAY)).toBe(true);
    declinePasskeyOffer("u", 30 * DAY);
    expect(passkeyOfferDue("u", 400 * DAY)).toBe(false);
  });

  it("keeps the answer of each account apart", () => {
    declinePasskeyOffer("u", 0);
    expect(passkeyOfferDue("someone-else", 0)).toBe(true);
  });
});
