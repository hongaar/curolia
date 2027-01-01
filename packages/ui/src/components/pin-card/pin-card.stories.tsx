import type { Meta, StoryObj } from "@storybook/react";

import { withMemoryRouter } from "../../storybook/decorators";
import { componentStoryMeta, storyDocs } from "../../storybook/docs";
import { TagBadge } from "../tag-badge";
import { MapCardMasonryGrid } from "../map-card/map-card";
import { PinCard, PinCardTagRow } from "./pin-card";

const meta = {
  title: "Pin card",
  component: PinCard,
  ...componentStoryMeta(
    "Masonry pin cards for map gallery views.",
    "Uses the same column grid as map cards. Cover photos keep their natural aspect ratio with title and metadata below.",
  ),
  args: {
    to: "/alex/europe/pin/naivasha",
    title: "Lake Naivasha",
    description: "Boat ride among hippos and fish eagles at sunrise.",
    coverUrl:
      "https://images.unsplash.com/photo-1516426122078-c23e76319801?w=1200&q=80&auto=format&fit=crop",
    dateLabel: "Jun 12, 2024",
    photoCountLabel: "8 photos",
    tags: (
      <PinCardTagRow>
        <TagBadge style={{ backgroundColor: "#3d9970", color: "white" }}>
          Safari
        </TagBadge>
      </PinCardTagRow>
    ),
  },
  decorators: [withMemoryRouter],
} satisfies Meta<typeof PinCard>;

export default meta;

type Story = StoryObj<typeof meta>;

export const Default: Story = {};

export const WithoutCover: Story = {
  args: {
    coverUrl: null,
    title: "Hell's Gate",
    description: "Cycling through the gorge.",
    dateLabel: "Jun 14, 2024",
    photoCountLabel: undefined,
    tags: (
      <PinCardTagRow>
        <TagBadge style={{ backgroundColor: "#ff851b", color: "white" }}>
          Hike
        </TagBadge>
      </PinCardTagRow>
    ),
  },
};

export const KnownCoverSize: Story = {
  args: {
    coverSize: { width: 1200, height: 800 },
  },
  parameters: storyDocs(
    "With `coverSize` (stored photo dimensions) the cover reserves its final height before the image loads, so masonry neighbours do not reflow.",
  ),
};

export const AccentHover: Story = {
  args: { accentColor: "#ffe66d" },
  parameters: storyDocs(
    "Hover the card: title takes the (contrast-clamped) tag color with underline.",
  ),
};

export const Active: Story = {
  args: { accentColor: "#ff851b", active: true },
  parameters: storyDocs(
    "Pin selected on the map (card also receives focus): tag-colored focus ring with halo, plus title color.",
  ),
};

export const Focused: Story = {
  args: { accentColor: "#2ecc40" },
  parameters: storyDocs(
    "Keyboard focus (Tab into the card): same ring as `Card` / `Button` focus, tinted by the tag color.",
  ),
  play: ({ canvasElement }) => {
    canvasElement.querySelector<HTMLElement>("a, button")?.focus();
  },
};

export const Narrow: Story = {
  args: {
    dateLabel: "21 – 25 December 2026",
    dateLabelCompact: "21 – 25 Dec 2026",
    photoCountLabelCompact: "8",
  },
  render: (args) => (
    <div style={{ width: "11.75rem" }}>
      <PinCard {...args} />
    </div>
  ),
  parameters: storyDocs(
    "Below 15rem (two columns on a phone) the footer becomes one line using `dateLabelCompact` and `photoCountLabelCompact`.",
  ),
};

export const MasonryGrid: Story = {
  render: () => (
    <MapCardMasonryGrid columns={4}>
      <PinCard
        to="/alex/europe/pin/a"
        title="Lake Naivasha"
        coverUrl="https://images.unsplash.com/photo-1516426122078-c23e76319801?w=800&q=80&auto=format&fit=crop"
        dateLabel="Jun 12"
        photoCountLabel="8 photos"
        tags={
          <PinCardTagRow>
            <TagBadge style={{ backgroundColor: "#3d9970", color: "white" }}>
              Safari
            </TagBadge>
          </PinCardTagRow>
        }
      />
      <PinCard
        to="/alex/europe/pin/b"
        title="Hell's Gate"
        dateLabel="Jun 14"
        tags={
          <PinCardTagRow>
            <TagBadge style={{ backgroundColor: "#ff851b", color: "white" }}>
              Hike
            </TagBadge>
          </PinCardTagRow>
        }
      />
      <PinCard
        to="/alex/europe/pin/c"
        title="Masai Mara"
        coverUrl="https://images.unsplash.com/photo-1516426122078-c23e76319801?w=600&q=80&auto=format&fit=crop"
        dateLabel="Jun 18"
        photoCountLabel="24 photos"
      />
    </MapCardMasonryGrid>
  ),
  parameters: storyDocs("Gallery grid using `MapCardMasonryGrid`."),
};

/** Width / height of the covers: mostly landscape, with portraits in between. */
const ORDER_DEMO_COVERS = [
  [4, 3],
  [4, 3],
  [3, 4],
  [4, 3],
  [3, 4],
  [3, 4],
  [4, 3],
  [4, 3],
  [1, 1],
  [4, 3],
  [3, 4],
  [4, 3],
  [4, 3],
  [3, 4],
] as const;

export const MasonryReadingOrder: Story = {
  render: () => (
    <MapCardMasonryGrid columns={4}>
      {ORDER_DEMO_COVERS.map(([width, height], index) => (
        <PinCard
          key={index}
          to={`/alex/europe/pin/${index + 1}`}
          title={`Pin ${index + 1}`}
          coverUrl={`data:image/svg+xml,${encodeURIComponent(
            `<svg xmlns="http://www.w3.org/2000/svg" width="${width * 100}" height="${height * 100}"><rect width="100%" height="100%" fill="#7c9a86"/></svg>`,
          )}`}
          coverSize={{ width, height }}
          dateLabel={`${index + 1} June`}
        />
      ))}
    </MapCardMasonryGrid>
  ),
  parameters: storyDocs(
    "Cards read from left to right, then top to bottom. A column that is much taller than the others is passed over.",
  ),
};
