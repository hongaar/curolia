import { describe, expect, it, vi } from "vitest";

import { shareInFlight } from "./share-in-flight";

describe("shareInFlight", () => {
  it("runs once for concurrent callers and again after settling", async () => {
    const scope = {};
    const load = vi.fn(async () => "value");

    const first = await Promise.all([
      shareInFlight(scope, "a", load),
      shareInFlight(scope, "a", load),
    ]);
    expect(first).toEqual(["value", "value"]);
    expect(load).toHaveBeenCalledTimes(1);

    await shareInFlight(scope, "a", load);
    expect(load).toHaveBeenCalledTimes(2);
  });

  it("keeps keys and scopes apart", async () => {
    const scope = {};
    const load = vi.fn(async () => "value");
    await Promise.all([
      shareInFlight(scope, "a", load),
      shareInFlight(scope, "b", load),
      shareInFlight({}, "a", load),
    ]);
    expect(load).toHaveBeenCalledTimes(3);
  });

  it("shares a failure without remembering it", async () => {
    const scope = {};
    const load = vi
      .fn<() => Promise<string>>()
      .mockRejectedValueOnce(new Error("offline"))
      .mockResolvedValue("value");

    const results = await Promise.allSettled([
      shareInFlight(scope, "a", load),
      shareInFlight(scope, "a", load),
    ]);
    expect(results.map((result) => result.status)).toEqual([
      "rejected",
      "rejected",
    ]);
    await expect(shareInFlight(scope, "a", load)).resolves.toBe("value");
  });
});
