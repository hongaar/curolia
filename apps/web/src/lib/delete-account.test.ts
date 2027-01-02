import { describe, expect, it } from "vitest";
import { confirmsDeletion, doomedMapLine, plural } from "./delete-account";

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
