import { describe, expect, it, vi } from "vitest";

import {
  movedCover,
  readOnlyFetch,
  without,
  withoutSecrets,
  withRetries,
} from "./copy-maps.mts";

describe("readOnlyFetch", () => {
  it("lets reads through and refuses writes before they are sent", async () => {
    const inner = vi.fn(async () => new Response("[]"));
    const read = readOnlyFetch(inner as unknown as typeof fetch);

    await read("https://a.test/rest/v1/maps");
    await read("https://a.test/rest/v1/maps", { method: "HEAD" });
    expect(inner).toHaveBeenCalledTimes(2);

    for (const method of ["POST", "PATCH", "put", "DELETE"]) {
      expect(() => read("https://a.test/rest/v1/maps", { method })).toThrow(
        /Refused/,
      );
    }
    expect(() =>
      read(new Request("https://a.test/rest/v1/maps", { method: "DELETE" })),
    ).toThrow(/Refused/);
    expect(inner).toHaveBeenCalledTimes(2);
  });
});

describe("withoutSecrets", () => {
  it("drops the calendar feed's address and keeps other settings", () => {
    expect(
      withoutSecrets({
        plugin_type_id: "ical",
        config: { feedToken: "secret", publishFeed: true, color: "red" },
      }),
    ).toEqual({ plugin_type_id: "ical", config: { color: "red" } });
  });
});

describe("without", () => {
  it("leaves out the named columns", () => {
    expect(without([{ id: 1, place_id: 2 }], "place_id")).toEqual([{ id: 1 }]);
  });
});

describe("movedCover", () => {
  const from = "https://from.test";
  const to = "https://to.test";

  it("points a stored cover at the other project", () => {
    expect(
      movedCover(
        `${from}/storage/v1/object/public/map-covers/map-1/cover.jpg?v=5`,
        from,
        to,
      ),
    ).toEqual({
      path: "map-1/cover.jpg",
      url: `${to}/storage/v1/object/public/map-covers/map-1/cover.jpg?v=5`,
    });
  });

  it("leaves covers from elsewhere alone", () => {
    expect(movedCover("https://else.test/cover.jpg", from, to)).toBeNull();
    expect(movedCover("not an address", from, to)).toBeNull();
  });
});

describe("withRetries", () => {
  it("tries again after a failure, and gives up with the last error", async () => {
    const once = vi.fn().mockRejectedValueOnce(new Error("520"));
    once.mockResolvedValue("done");
    expect(await withRetries(once, [0, 0])).toBe("done");
    expect(once).toHaveBeenCalledTimes(2);

    const never = vi.fn().mockRejectedValue(new Error("520"));
    await expect(withRetries(never, [0, 0])).rejects.toThrow("520");
    expect(never).toHaveBeenCalledTimes(3);
  });
});
