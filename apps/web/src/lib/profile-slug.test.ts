import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  profileSlugSaveErrorMessage,
  validateProfileSlugInput,
} from "./profile-slug";

const rpc = vi.hoisted(() => vi.fn());
vi.mock("@/lib/supabase", () => ({ supabase: { rpc } }));

describe("profileSlugSaveErrorMessage", () => {
  it("maps profile_slug_redirects RLS errors", () => {
    expect(
      profileSlugSaveErrorMessage({
        message:
          'new row violates row-level security policy for table "profile_slug_redirects"',
      }),
    ).toBe("That profile URL is already taken. Try a different one.");
  });

  it("maps unique profile slug violations", () => {
    expect(
      profileSlugSaveErrorMessage({
        code: "23505",
        message:
          'duplicate key value violates unique constraint "profiles_slug_key"',
      }),
    ).toBe("That profile URL is already taken. Try a different one.");
  });
});

describe("validateProfileSlugInput", () => {
  let claimed: string;

  beforeEach(() => {
    rpc.mockImplementation((name: string, args: { p_raw?: string }) =>
      Promise.resolve({
        data: name === "slugify_text" ? args.p_raw?.toLowerCase() : claimed,
        error: null,
      }),
    );
  });

  it("says that a name is not available, whether it is taken or reserved", async () => {
    claimed = "user-1a2b3c4d";
    expect(await validateProfileSlugInput("me", "Admin", "anna")).toBe(
      "“admin” is not available. Try a different profile URL.",
    );
  });

  it("accepts a free name and the person's own", async () => {
    claimed = "anna-b";
    expect(await validateProfileSlugInput("me", "anna-b", "anna")).toBeNull();
    expect(await validateProfileSlugInput("me", "admin", "admin")).toBeNull();
  });
});
