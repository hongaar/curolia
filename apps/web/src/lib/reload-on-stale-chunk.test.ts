import { beforeEach, describe, expect, it } from "vitest";

import { shouldReloadForStaleChunk } from "./reload-on-stale-chunk";

describe("shouldReloadForStaleChunk", () => {
  beforeEach(() => sessionStorage.clear());

  it("reloads once, then gives up until the cooldown has passed", () => {
    const now = 1_800_000_000_000;
    expect(shouldReloadForStaleChunk(sessionStorage, now)).toBe(true);
    expect(shouldReloadForStaleChunk(sessionStorage, now + 5_000)).toBe(false);
    expect(shouldReloadForStaleChunk(sessionStorage, now + 61_000)).toBe(true);
  });
});
