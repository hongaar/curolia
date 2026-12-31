const DAY_MS = 24 * 60 * 60 * 1000;

function parseYmdDay(ymd: string): number | null {
  const parts = ymd.trim().split("-").map(Number);
  if (parts.length !== 3 || parts.some((n) => Number.isNaN(n))) return null;
  const [y, m, d] = parts;
  return Date.UTC(y, m - 1, d) / DAY_MS;
}

/**
 * Days between each stop and the one before it; 0 for the first stop and for
 * stops on the same date. An unreadable date counts as one day.
 */
export function computeTripTimelineDayGaps(
  items: { date: string }[],
): number[] {
  const days = items.map((item) => parseYmdDay(item.date));
  return days.map((day, index) => {
    if (index === 0) return 0;
    const previous = days[index - 1];
    if (day == null || previous == null) return 1;
    return Math.abs(day - previous);
  });
}
