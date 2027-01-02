import { describe, expect, it } from "vitest";
import { confirms, deleteAccount } from "./delete-account.ts";

function setUp(options: { failDelete?: boolean; failBucket?: string } = {}) {
  const done: string[] = [];
  return {
    done,
    deps: {
      files: async () => [
        { bucket_id: "avatars", path: "u1/me.jpg" },
        { bucket_id: "pin-photos", path: "m1/a.jpg" },
        { bucket_id: "pin-photos", path: "m1/b.jpg" },
      ],
      deleteAccount: async () => {
        if (options.failDelete) throw new Error("refused");
        done.push("account");
      },
      remove: async (bucket: string, paths: string[]) => {
        if (bucket === options.failBucket) throw new Error("storage is down");
        done.push(...paths.map((path) => `${bucket}/${path}`));
      },
    },
  };
}

describe("deleteAccount", () => {
  it("deletes the account before its files", async () => {
    const { deps, done } = setUp();
    expect(await deleteAccount(deps)).toBe(0);
    expect(done).toEqual([
      "account",
      "avatars/u1/me.jpg",
      "pin-photos/m1/a.jpg",
      "pin-photos/m1/b.jpg",
    ]);
  });

  it("keeps every file when the account could not be deleted", async () => {
    const { deps, done } = setUp({ failDelete: true });
    await expect(deleteAccount(deps)).rejects.toThrow("refused");
    expect(done).toEqual([]);
  });

  it("still succeeds when files stay behind, and counts them", async () => {
    const { deps, done } = setUp({ failBucket: "pin-photos" });
    expect(await deleteAccount(deps)).toBe(2);
    expect(done).toEqual(["account", "avatars/u1/me.jpg"]);
  });
});

describe("confirms", () => {
  it("takes the person's own email address, however it is typed", () => {
    expect(confirms(" Anna@Example.com ", "anna@example.com")).toBe(true);
  });

  it("refuses anything else", () => {
    expect(confirms("anna@example.org", "anna@example.com")).toBe(false);
    expect(confirms("", "anna@example.com")).toBe(false);
    expect(confirms(undefined, "anna@example.com")).toBe(false);
    expect(confirms("", undefined)).toBe(false);
  });
});
