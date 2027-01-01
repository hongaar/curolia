import { afterEach, beforeEach, describe, expect, it } from "vitest";

import { mayHaveSession } from "./stored-session";

describe("mayHaveSession", () => {
  beforeEach(() => {
    localStorage.clear();
    window.history.replaceState(null, "", "/");
  });
  afterEach(() => {
    localStorage.clear();
    window.history.replaceState(null, "", "/");
  });

  it("is false for a first visit", () => {
    localStorage.setItem("theme", "dark");
    expect(mayHaveSession()).toBe(false);
  });

  it("is true when Supabase saved a session", () => {
    localStorage.setItem("sb-abcdef-auth-token", "{}");
    expect(mayHaveSession()).toBe(true);
  });

  it("is true when returning from an auth link", () => {
    window.history.replaceState(null, "", "/#access_token=abc&type=signup");
    expect(mayHaveSession()).toBe(true);
    window.history.replaceState(null, "", "/?code=abc");
    expect(mayHaveSession()).toBe(true);
  });

  it("is true in the Android app, whose session is in native code", () => {
    expect(mayHaveSession("android")).toBe(true);
  });
});
