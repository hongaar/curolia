import { formatPinDateRange } from "@/lib/pin-dates";
import {
  orderedPinTravelSequence,
  pinSequenceDisplayTitle,
  pinSequenceTagColor,
} from "@/lib/pin-sequence";
import type { PinWithTags } from "@/lib/pin-with-tags";
import type { PinTimelineItem } from "@curolia/ui/pin-timeline";

const DAY_MS = 86_400_000;
const MAX_GAP_REM = 7;
/** From here on the line no longer shows how long the gap is. */
const SHORTENED_GAP_DAYS = 60;

function utcDay(ymd: string): number {
  return Date.parse(`${ymd.trim().slice(0, 10)}T00:00:00Z`) / DAY_MS;
}

/** Longer gaps in time get more room, but ever less so: years apart must stay scrollable. */
export function timelineGapRem(days: number): number {
  if (!(days > 0)) return 0;
  return Math.min(MAX_GAP_REM, Math.log2(1 + days));
}

function periodLabel(
  date: string,
  previous: string | null,
  locale?: Intl.LocalesArgument,
): string | undefined {
  const month = date.slice(0, 7);
  if (previous?.slice(0, 7) === month) return undefined;
  const sameYear = previous?.slice(0, 4) === date.slice(0, 4);
  return new Date(`${month}-01T00:00:00Z`).toLocaleDateString(locale, {
    month: "long",
    timeZone: "UTC",
    ...(sameYear ? {} : { year: "numeric" }),
  });
}

/** Oldest pin first; pins without a date follow at the end, off the line. */
export function pinTimelineItems(
  pins: PinWithTags[],
  photoUrlByPinId: Record<string, string>,
  locale?: Intl.LocalesArgument,
): PinTimelineItem[] {
  const base = (pin: PinWithTags) => ({
    id: pin.id,
    title: pinSequenceDisplayTitle(pin),
    color: pinSequenceTagColor(pin),
    emoji: pin.pin_tags?.[0]?.tags?.icon_emoji?.trim() || null,
    photoUrl: photoUrlByPinId[pin.id] ?? null,
  });

  let previousDate: string | null = null;
  let previousEnd: number | null = null;
  const dated = orderedPinTravelSequence(pins).map((pin): PinTimelineItem => {
    const date = pin.date!.trim();
    const days = previousEnd === null ? 0 : utcDay(date) - previousEnd;
    const item = {
      ...base(pin),
      dateLabel: formatPinDateRange(date, pin.end_date, locale, "short"),
      periodLabel: periodLabel(date, previousDate, locale),
      gapRem: timelineGapRem(days),
      gapShortened: days >= SHORTENED_GAP_DAYS,
    };
    previousDate = date;
    previousEnd = Math.max(
      previousEnd ?? -Infinity,
      utcDay(pin.end_date?.trim() || date),
    );
    return item;
  });

  const undated = pins
    .filter((pin) => !pin.date?.trim())
    .map((pin, index): PinTimelineItem => ({
      ...base(pin),
      offLine: true,
      periodLabel: index === 0 ? "No date" : undefined,
    }));

  return [...dated, ...undated];
}
