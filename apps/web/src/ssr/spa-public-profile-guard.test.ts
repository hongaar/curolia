import { beforeEach, describe, expect, it, vi } from "vitest";

import { resolveProfileBySlug } from "@/lib/resolve-profile-slug";
import type { ProfileVisibility } from "@/lib/visibility";
import { spaPublicProfileGuard } from "@/ssr/spa-public-profile-guard";

vi.mock("@/lib/resolve-profile-slug", () => ({
  resolveProfileBySlug: vi.fn(),
}));

const template =
  '<html><head><title>x</title></head><body><div id="root"></div></body></html>';
const BROWSER_UA =
  "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36";

const resolve = vi.mocked(resolveProfileBySlug);

function profileIs(visibility: ProfileVisibility) {
  resolve.mockResolvedValue({
    profileId: "1",
    canonicalSlug: "sam",
    redirected: false,
    visibility,
  });
}

function guard(pathname: string, userAgent: string) {
  return spaPublicProfileGuard(
    pathname,
    "https://curolia.com",
    template,
    userAgent,
  );
}

describe("spaPublicProfileGuard", () => {
  beforeEach(() => resolve.mockReset());

  it.each(["Googlebot/2.1", "GPTBot/1.0", "ClaudeBot/1.0"])(
    "refuses %s on an unlisted profile",
    async (userAgent) => {
      profileIs("unlisted");
      const result = await guard("/sam", userAgent);
      expect(result?.blocked.status).toBe(403);
      expect(result?.blocked.headers?.["X-Robots-Tag"]).toContain("noindex");
      expect(result?.blocked.html).toContain(
        "Profile not available to crawlers",
      );
    },
  );

  it("lets browsers through without a lookup", async () => {
    expect(await guard("/sam", BROWSER_UA)).toBeNull();
    expect(resolve).not.toHaveBeenCalled();
  });

  it("lets crawlers see public and unknown profiles", async () => {
    profileIs("public");
    expect(await guard("/sam", "Googlebot/2.1")).toBeNull();
    resolve.mockResolvedValue(null);
    expect(await guard("/sam", "Googlebot/2.1")).toBeNull();
  });

  it("ignores app routes", async () => {
    expect(await guard("/settings", "Googlebot/2.1")).toBeNull();
    expect(resolve).not.toHaveBeenCalled();
  });
});
