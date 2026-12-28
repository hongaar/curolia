import type { SupabaseClient } from "@supabase/supabase-js";
import { beforeEach, describe, expect, it, vi } from "vitest";

import type { Database } from "@/lib/database.types";
import { resolveProfileBySlug } from "@/lib/resolve-profile-slug";
import type { ProfileVisibility } from "@/lib/visibility";
import { renderProfileRoute } from "@/ssr/profile-page";

vi.mock("@/lib/resolve-profile-slug", () => ({
  resolveProfileBySlug: vi.fn(),
}));

const template =
  '<html><head><title>x</title></head><body><div id="root"></div></body></html>';
const BROWSER_UA =
  "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36";
const CRAWLER_UAS = ["Googlebot/2.1", "GPTBot/1.0", "ClaudeBot/1.0"];

const resolve = vi.mocked(resolveProfileBySlug);

function profileIs(visibility: ProfileVisibility, redirected = false) {
  resolve.mockResolvedValue({
    profileId: "1",
    canonicalSlug: "sam",
    redirected,
    visibility,
  });
}

/** Answers every table query with the given rows. */
function clientWith(rows: { profiles: unknown; maps: unknown[] }) {
  const from = vi.fn((table: "profiles" | "maps") => {
    const result = Promise.resolve({ data: rows[table], error: null });
    const query = {
      select: () => query,
      eq: () => query,
      maybeSingle: () => result,
      order: () => result,
    };
    return query;
  });
  return { from } as unknown as SupabaseClient<Database> & {
    from: typeof from;
  };
}

const client = clientWith({
  profiles: {
    slug: "sam",
    display_name: "Sam <3 $& maps",
    bio: "I walk a lot.",
    avatar_url: null,
    gravatar_hash: null,
  },
  maps: [
    {
      id: "m1",
      name: "Tenerife",
      slug: "tenerife",
      description: null,
      cover_url: null,
      icon_emoji: null,
    },
  ],
});

function render(userAgent: string, slug = "sam") {
  return renderProfileRoute(
    slug,
    "https://curolia.com",
    template,
    userAgent,
    client,
  );
}

describe("renderProfileRoute", () => {
  beforeEach(() => {
    resolve.mockReset();
    client.from.mockClear();
  });

  it.each([...CRAWLER_UAS, BROWSER_UA])(
    "serves %s an indexable public profile",
    async (userAgent) => {
      profileIs("public");
      const result = await render(userAgent);
      expect(result?.status).toBe(200);
      expect(result?.html).not.toContain("noindex");
      expect(result?.html).toContain(
        "<title>Sam &lt;3 $&amp; maps — Curolia</title>",
      );
      expect(result?.html).toContain('content="I walk a lot."');
      expect(result?.html).toContain('href="https://curolia.com/sam"');
      expect(result?.html).toContain('href="/sam/tenerife"');
    },
  );

  it.each(["unlisted", "restricted"] as const)(
    "refuses crawlers on %s profiles and gives browsers the app shell",
    async (visibility) => {
      profileIs(visibility);
      for (const userAgent of CRAWLER_UAS) {
        const result = await render(userAgent);
        expect(result?.status).toBe(403);
        expect(result?.headers?.["X-Robots-Tag"]).toContain("noindex");
      }
      expect(await render(BROWSER_UA)).toBeNull();
      expect(client.from).not.toHaveBeenCalled();
    },
  );

  it("leaves private and unknown profiles to the app shell", async () => {
    profileIs("private");
    expect(await render("Googlebot/2.1")).toBeNull();
    resolve.mockResolvedValue(null);
    expect(await render("Googlebot/2.1")).toBeNull();
    expect(client.from).not.toHaveBeenCalled();
  });

  it("redirects an old slug of a public profile", async () => {
    profileIs("public", true);
    expect(await render("Googlebot/2.1", "sammy")).toMatchObject({
      status: 301,
      headers: { Location: "/sam" },
    });
  });
});
