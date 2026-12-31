import { useStableCallback } from "@/hooks/use-stable-callback";
import { pinTimelineItems } from "@/lib/pin-timeline";
import type { PinWithTags } from "@/lib/pin-with-tags";
import { PinTimeline, PinTimelineEmpty } from "@curolia/ui/pin-timeline";
import { useMemo } from "react";

/** Experiment behind `featureFlags.timelineView`: the map's pins by date, in a panel below the map. */
export function MapTimelinePanel({
  pins,
  hasPins,
  loading,
  photoUrlByPinId,
  activePinId,
  onSelectPin,
  onPinHover,
  onPinHoverEnd,
}: {
  /** Pins that match the tag filters. */
  pins: PinWithTags[];
  /** Whether the map has any pins before filtering. */
  hasPins: boolean;
  loading: boolean;
  photoUrlByPinId: Record<string, string>;
  activePinId: string | null;
  onSelectPin: (pinId: string) => void;
  onPinHover: (pinId: string) => void;
  onPinHoverEnd: () => void;
}) {
  const items = useMemo(
    () => pinTimelineItems(pins, photoUrlByPinId),
    [pins, photoUrlByPinId],
  );
  const handleSelect = useStableCallback(onSelectPin);
  const handleHover = useStableCallback(onPinHover);
  const handleHoverEnd = useStableCallback(onPinHoverEnd);

  if (loading) return null;
  if (items.length === 0) {
    return (
      <PinTimelineEmpty>
        {hasPins
          ? "No pins match the current filters."
          : "No pins yet. Add one and it shows up here."}
      </PinTimelineEmpty>
    );
  }

  return (
    <PinTimeline
      items={items}
      activeId={activePinId}
      onSelect={handleSelect}
      onHover={handleHover}
      onHoverEnd={handleHoverEnd}
    />
  );
}
