import type { Meta, StoryObj } from "@storybook/react";

import { useStoryArgs } from "../../storybook/args";
import { componentStoryMeta, storyDocs } from "../../storybook/docs";
import {
  PinTimeline,
  PinTimelineEmpty,
  type PinTimelineItem,
} from "./pin-timeline";

const TRIP: PinTimelineItem[] = [
  {
    id: "naivasha",
    title: "Lake Naivasha",
    dateLabel: "12 – 13 Jun",
    periodLabel: "June 2024",
    color: "#3d9970",
    photoUrl:
      "https://images.unsplash.com/photo-1516426122078-c23e76319801?w=400&q=70&auto=format&fit=crop",
  },
  {
    id: "gorge",
    title: "Hell's Gate",
    dateLabel: "14 Jun",
    color: "#ff851b",
    emoji: "🥾",
    gapRem: 0.75,
  },
  {
    id: "lamu",
    title: "Dhow to a very quiet beach near Lamu",
    dateLabel: "2 Jul",
    periodLabel: "July",
    color: "#3b6ea5",
    gapRem: 3.5,
  },
  {
    id: "lisbon",
    title: "Lisbon",
    dateLabel: "9 Mar",
    periodLabel: "March 2025",
    color: null,
    gapRem: 6,
    gapShortened: true,
  },
];

const meta = {
  title: "Pin timeline",
  component: PinTimeline,
  ...componentStoryMeta(
    "Pins in order of date on a horizontal line, below the map in the timeline view.",
    "Fills its parent's height. The caller works out the gaps and period labels. A vertical mouse wheel scrolls along the line, and the active pin is scrolled into view.",
  ),
  args: { items: TRIP, activeId: "gorge", onSelect: () => undefined },
  decorators: [
    (Story) => (
      <div style={{ height: "16rem" }}>
        <Story />
      </div>
    ),
  ],
  render: function Render(args) {
    const [, updateArgs] = useStoryArgs<{ activeId: string }>();
    return (
      <PinTimeline {...args} onSelect={(id) => updateArgs({ activeId: id })} />
    );
  },
} satisfies Meta<typeof PinTimeline>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

export const WithUndatedPins: Story = {
  args: {
    activeId: null,
    items: [
      ...TRIP,
      {
        id: "someday",
        title: "Someday",
        periodLabel: "No date",
        color: "#8b4b9b",
        offLine: true,
      },
    ],
  },
  parameters: storyDocs("Pins without a date come last and are off the line."),
};

export const LongScroll: Story = {
  args: {
    activeId: "20-lamu",
    items: Array.from({ length: 30 }, (_, index) =>
      TRIP.map((item) => ({ ...item, id: `${index}-${item.id}` })),
    ).flat(),
  },
  parameters: storyDocs("Opens with the active pin in view."),
};

export const Empty: Story = {
  render: () => (
    <PinTimelineEmpty>No pins match the current filters.</PinTimelineEmpty>
  ),
};
