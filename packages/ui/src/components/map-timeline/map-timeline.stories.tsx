import type { Meta, StoryObj } from "@storybook/react";
import { useStoryArgs } from "../../storybook/args";
import { componentStoryMeta, storyDocs } from "../../storybook/docs";
import { storyFrameStyles } from "../../storybook/story-frame";
import {
  MapHost,
  MapLayer,
  MapPageRoot,
  MapVignette,
  useMapTimelinePhase,
} from "../map";
import { PinTimeline } from "../pin-timeline";
import { MapTimelineDock, MapTimelineHandle } from "./map-timeline";

const meta = {
  title: "Map Timeline",
  ...componentStoryMeta(
    `Panel below the map with a handle that opens and closes it.`,
    `Pass the phase from \`useMapTimelinePhase\` (\`@curolia/ui/map\`) to \`MapLayer\` and \`MapTimelineDock\`. Load this module lazily: its styles are not part of the map's own.`,
  ),
  component: MapTimelineHandle,
} satisfies Meta;

export default meta;
type Story = StoryObj;

function MockMapSurface() {
  return <div className={storyFrameStyles.mapPlaceholder} aria-hidden />;
}

function TimelineDemo({
  expanded,
  onExpandedChange,
}: {
  expanded: boolean;
  onExpandedChange: (expanded: boolean) => void;
}) {
  const phase = useMapTimelinePhase(expanded);
  return (
    <div
      style={{
        height: "32rem",
        width: "100%",
        position: "relative",
        overflow: "hidden",
      }}
    >
      <MapPageRoot>
        <MapLayer timeline={phase}>
          <MapHost>
            <MockMapSurface />
          </MapHost>
          <MapVignette />
          <MapTimelineHandle
            expanded={expanded}
            onExpandedChange={onExpandedChange}
          />
        </MapLayer>
        {phase === "collapsed" ? null : (
          <MapTimelineDock phase={phase}>
            <PinTimeline
              items={[
                {
                  id: "paris",
                  title: "Paris",
                  color: "#2d6a5d",
                  dateLabel: "1 Jun",
                  periodLabel: "June 2025",
                },
                {
                  id: "lyon",
                  title: "Lyon",
                  color: "#c45c26",
                  dateLabel: "5 Jun",
                  gapRem: 2.3,
                },
              ]}
              onSelect={() => undefined}
            />
          </MapTimelineDock>
        )}
      </MapPageRoot>
    </div>
  );
}

export const Default: Story = {
  parameters: storyDocs(
    "The timeline is a panel below the map. The handle opens and closes it with a tap or a swipe, and the map makes room.",
  ),
  render: function Render() {
    const [{ expanded = false }, updateArgs] = useStoryArgs<{
      expanded?: boolean;
    }>();
    return (
      <TimelineDemo
        expanded={expanded}
        onExpandedChange={(next) => updateArgs({ expanded: next })}
      />
    );
  },
};
