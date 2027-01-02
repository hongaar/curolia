import { describe, expect, it } from "vitest";
import {
  confirmsDeletion,
  doomedMapLine,
  plural,
  whatStays,
} from "./delete-account";

describe("doomedMapLine", () => {
  it("counts pins and photos", () => {
    expect(
      doomedMapLine({ name: "A", emoji: null, pins: 1, photos: 0, members: 0 }),
    ).toBe("1 pin, 0 photos");
  });

  it("says who else loses a shared map", () => {
    expect(
      doomedMapLine({
        name: "A",
        emoji: null,
        pins: 12,
        photos: 1,
        members: 1,
      }),
    ).toBe("12 pins, 1 photo, shared with 1 person");
    expect(
      doomedMapLine({ name: "A", emoji: null, pins: 2, photos: 3, members: 2 }),
    ).toBe("2 pins, 3 photos, shared with 2 people");
  });
});

describe("plural", () => {
  it("adds an s unless told otherwise", () => {
    expect(plural(1, "map")).toBe("1 map");
    expect(plural(3, "map")).toBe("3 maps");
    expect(plural(0, "person", "people")).toBe("0 people");
  });
});

describe("confirmsDeletion", () => {
  it("takes the account's address in any case, with spaces around it", () => {
    expect(confirmsDeletion(" Anna@Example.com ", "anna@example.com")).toBe(
      true,
    );
  });

  it("refuses another address, nothing, and an account without one", () => {
    expect(confirmsDeletion("ann@example.com", "anna@example.com")).toBe(false);
    expect(confirmsDeletion("", "anna@example.com")).toBe(false);
    expect(confirmsDeletion("", undefined)).toBe(false);
  });
});

describe("whatStays", () => {
  it("says what stays on other people's maps, and that comments go", () => {
    expect(
      whatStays({ maps: [], joined_maps: 1, pins_elsewhere: 4, comments: 1 }),
    ).toBe(
      "You are a member of 1 map of other people. What you added there (4 pins, with photos) stays on those maps without your name. Delete it first if you want it gone. Your 1 comment there is deleted.",
    );
    expect(
      whatStays({ maps: [], joined_maps: 2, pins_elsewhere: 0, comments: 0 }),
    ).toBe(
      "You are a member of 2 maps of other people. Those maps stay as they are.",
    );
  });
});
