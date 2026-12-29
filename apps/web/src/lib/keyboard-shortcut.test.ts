import { describe, expect, it } from "vitest";
import {
  formatShortcutKeys,
  formatShortcutLabel,
  matchesShortcut,
} from "./keyboard-shortcut";

describe("formatShortcutKeys", () => {
  it("returns individual key labels", () => {
    expect(formatShortcutKeys({ key: "k" }, true)).toEqual(["⌘", "K"]);
    expect(formatShortcutKeys({ key: "m", shift: true }, true)).toEqual([
      "⌘",
      "⇧",
      "M",
    ]);
    expect(formatShortcutKeys({ key: "p", shift: true }, false)).toEqual([
      "Ctrl",
      "Shift",
      "P",
    ]);
  });
});

describe("formatShortcutLabel", () => {
  it("formats mac shortcuts", () => {
    expect(formatShortcutLabel({ key: "k" }, true)).toBe("⌘K");
    expect(formatShortcutLabel({ key: ",", shift: true }, true)).toBe("⌘⇧,");
  });

  it("formats windows shortcuts", () => {
    expect(formatShortcutLabel({ key: "k" }, false)).toBe("Ctrl+K");
    expect(formatShortcutLabel({ key: "p", shift: true }, false)).toBe(
      "Ctrl+Shift+P",
    );
  });
});

describe("matchesShortcut", () => {
  it("matches modifier shortcuts", () => {
    const event = {
      metaKey: true,
      ctrlKey: false,
      shiftKey: false,
      altKey: false,
      key: "k",
    } as KeyboardEvent;
    expect(matchesShortcut(event, { key: "k" })).toBe(true);
    expect(matchesShortcut(event, { key: "p", shift: true })).toBe(false);
  });

  const press = (event: Partial<KeyboardEvent>) =>
    ({
      metaKey: false,
      ctrlKey: true,
      shiftKey: false,
      altKey: false,
      ...event,
    }) as KeyboardEvent;

  it("matches keys that Shift or Alt turns into another character", () => {
    expect(
      matchesShortcut(press({ shiftKey: true, key: "<", code: "Comma" }), {
        key: ",",
        shift: true,
      }),
    ).toBe(true);
    expect(
      matchesShortcut(press({ shiftKey: true, key: "?", code: "Slash" }), {
        key: "/",
        shift: true,
      }),
    ).toBe(true);
    expect(
      matchesShortcut(press({ altKey: true, key: "µ", code: "KeyM" }), {
        key: "m",
        alt: true,
      }),
    ).toBe(true);
    expect(
      matchesShortcut(press({ altKey: true, key: "¡", code: "Digit1" }), {
        key: "1",
        alt: true,
      }),
    ).toBe(true);
  });

  it("trusts the typed letter on other keyboard layouts", () => {
    // Dvorak has W where a US keyboard has the comma.
    expect(
      matchesShortcut(press({ shiftKey: true, key: "W", code: "Comma" }), {
        key: ",",
        shift: true,
      }),
    ).toBe(false);
  });

  it("does not match by position without Shift or Alt", () => {
    expect(
      matchesShortcut(press({ key: ";", code: "Comma" }), { key: "," }),
    ).toBe(false);
  });
});
