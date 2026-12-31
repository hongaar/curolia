import { DEFAULT_PIN_TAG_COLOR } from "@/lib/preset-pin-tag-colors";

export function pinRouteColor(value: string | null | undefined): string {
  const trimmed = value?.trim();
  return trimmed || DEFAULT_PIN_TAG_COLOR;
}
