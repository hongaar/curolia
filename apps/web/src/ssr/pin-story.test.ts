import { describe, expect, it } from "vitest";

import { pinPathFromUrl, storyParagraphs } from "./pin-story";

describe("storyParagraphs", () => {
  it("splits on blank lines and drops the marks of Markdown", () => {
    expect(
      storyParagraphs(
        "## Day one\n\nWe saw **very** many\n[elephants](https://example.com).\n\n![a photo](x.jpg)\n\n- and a lion",
      ),
    ).toEqual(["Day one", "We saw very many elephants.", "and a lion"]);
  });

  it("gives nothing for a pin without text", () => {
    expect(storyParagraphs(null)).toEqual([]);
    expect(storyParagraphs("  \n\n ")).toEqual([]);
  });
});

describe("pinPathFromUrl", () => {
  it("takes a whole address or a path of a pin", () => {
    expect(pinPathFromUrl("https://curolia.com/anna/kenya/pin/tsavo")).toBe(
      "/anna/kenya/pin/tsavo",
    );
    expect(pinPathFromUrl(" /anna/kenya/pin/tsavo ")).toBe(
      "/anna/kenya/pin/tsavo",
    );
  });

  it("refuses addresses that are not a pin", () => {
    expect(pinPathFromUrl("https://curolia.com/anna/kenya/blog")).toBeNull();
    expect(pinPathFromUrl("https://curolia.com/privacy")).toBeNull();
    expect(pinPathFromUrl("")).toBeNull();
  });
});
