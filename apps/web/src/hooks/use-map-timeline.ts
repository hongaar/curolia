import {
  readTimelineExpanded,
  writeTimelineExpanded,
} from "@/lib/map-timeline-storage";
import { whenIdle } from "@/lib/preload-app-area";
import { useMapTimelinePhase } from "@curolia/ui/map";
import { useCallback, useEffect, useState } from "react";

// Few maps show a timeline, so its parts and styles stay out of the map's first load.
const loadFrame = () => import("@curolia/ui/map-timeline");
const loadPanel = () => import("@/components/map/map-timeline-panel");

type Loaded<Load extends () => Promise<unknown>> = Awaited<ReturnType<Load>>;

/**
 * Whether the timeline below the map is open, and its parts once they are
 * loaded. They are kept here and not in `lazy()`, which shows a part some time
 * after it is first asked for: the panel would miss its own slide.
 */
export function useMapTimeline({
  pinsPending,
  hasDatedPins,
  enabled,
}: {
  pinsPending: boolean;
  /** Tag filters do not count, so the handle stays put while filtering. */
  hasDatedPins: boolean;
  enabled: boolean;
}) {
  const [expanded, setExpanded] = useState(readTimelineExpanded);
  const onExpandedChange = useCallback((next: boolean) => {
    setExpanded(next);
    writeTimelineExpanded(next);
  }, []);

  // While another map's pins load, an expanded timeline stays.
  const available = enabled && (pinsPending ? expanded : hasDatedPins);

  const [frame, setFrame] = useState<Loaded<typeof loadFrame> | null>(null);
  useEffect(() => {
    if (!available || frame) return;
    let active = true;
    loadFrame().then(
      (loaded) => active && setFrame(loaded),
      () => undefined,
    );
    return () => {
      active = false;
    };
  }, [available, frame]);

  const [panel, setPanel] = useState<Loaded<typeof loadPanel> | null>(null);
  useEffect(() => {
    if (!available || panel) return;
    let active = true;
    const load = () => {
      loadPanel().then(
        (loaded) => active && setPanel(loaded),
        () => undefined,
      );
    };
    // Ready before the handle is used, but after the map itself has loaded.
    let cancelIdle: (() => void) | undefined;
    const timer = setTimeout(
      () => {
        cancelIdle = expanded ? (load(), undefined) : whenIdle(load);
      },
      expanded ? 0 : 1500,
    );
    return () => {
      active = false;
      clearTimeout(timer);
      cancelIdle?.();
    };
  }, [available, expanded, panel]);

  // A map that opens with its timeline starts at its smaller size, with room
  // for the panel to slide into once that and the pins are there.
  const [openFromStart] = useState(expanded);
  const phase = useMapTimelinePhase(
    available && expanded && (openFromStart || panel !== null),
  );
  const [ready, setReady] = useState(false);
  if (!ready && frame && !pinsPending && (!expanded || panel)) setReady(true);

  return {
    expanded,
    onExpandedChange,
    available,
    phase,
    open: phase !== "collapsed",
    Handle: available && ready && frame ? frame.MapTimelineHandle : null,
    Dock:
      phase !== "collapsed" && ready && frame ? frame.MapTimelineDock : null,
    Panel: panel?.MapTimelinePanel ?? null,
  };
}
