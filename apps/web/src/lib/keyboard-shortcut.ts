export type ShortcutBinding = {
  key: string;
  shift?: boolean;
  alt?: boolean;
};

export function isApplePlatform(): boolean {
  if (typeof navigator === "undefined") return false;
  const nav = navigator as Navigator & {
    userAgentData?: { platform?: string };
  };
  const platform = nav.userAgentData?.platform ?? nav.platform ?? "";
  return /Mac|iPhone|iPad|iPod/i.test(platform);
}

export function formatShortcutKeys(
  shortcut: ShortcutBinding,
  isApple = isApplePlatform(),
): string[] {
  const mod = isApple ? "⌘" : "Ctrl";
  const keys: string[] = [mod];
  if (shortcut.shift) keys.push(isApple ? "⇧" : "Shift");
  if (shortcut.alt) keys.push(isApple ? "⌥" : "Alt");
  keys.push(
    shortcut.key.length === 1 ? shortcut.key.toUpperCase() : shortcut.key,
  );
  return keys;
}

export function formatShortcutLabel(
  shortcut: ShortcutBinding,
  isApple = isApplePlatform(),
): string {
  const keys = formatShortcutKeys(shortcut, isApple);
  return isApple ? keys.join("") : keys.join("+");
}

/** `KeyboardEvent.code` of a shortcut key on a US keyboard. */
function shortcutKeyCode(key: string): string {
  if (/^[a-z]$/i.test(key)) return `Key${key.toUpperCase()}`;
  if (/^[0-9]$/.test(key)) return `Digit${key}`;
  if (key === ",") return "Comma";
  if (key === "/") return "Slash";
  return key;
}

export function matchesShortcut(
  event: KeyboardEvent,
  shortcut: ShortcutBinding,
): boolean {
  const mod = event.metaKey || event.ctrlKey;
  if (!mod) return false;
  if (Boolean(shortcut.shift) !== event.shiftKey) return false;
  if (Boolean(shortcut.alt) !== event.altKey) return false;
  const key = event.key.toLowerCase();
  if (key === shortcut.key.toLowerCase()) return true;
  // Shift and Alt change the typed character (Shift+, is "<" on a US keyboard,
  // Option+M is "µ" on a Mac), so compare the physical key instead. A typed
  // letter is reliable on every layout and never needs this.
  if (!shortcut.shift && !shortcut.alt) return false;
  if (/^[a-z]$/.test(key)) return false;
  return event.code === shortcutKeyCode(shortcut.key);
}

export function isEditableKeyboardTarget(target: EventTarget | null): boolean {
  if (!(target instanceof HTMLElement)) return false;
  const tag = target.tagName;
  if (tag === "INPUT" || tag === "TEXTAREA" || tag === "SELECT") return true;
  return target.isContentEditable;
}
