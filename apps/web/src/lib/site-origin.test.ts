import { siteOrigin } from "@/lib/site-origin";
import { afterEach, describe, expect, it, vi } from "vitest";

describe("siteOrigin", () => {
  afterEach(() => vi.unstubAllEnvs());

  it("is the page's own address in a browser", () => {
    expect(siteOrigin(false)).toBe(window.location.origin);
  });

  it("is the website in the apps, never the phone's own address", () => {
    expect(siteOrigin(true)).toBe("https://curolia.com");
    vi.stubEnv("VITE_SITE_ORIGIN", "https://next.curolia.com");
    expect(siteOrigin(true)).toBe("https://next.curolia.com");
  });
});
