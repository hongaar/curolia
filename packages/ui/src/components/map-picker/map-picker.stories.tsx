import type { Meta, StoryObj } from "@storybook/react";
import { componentStoryMeta, storyDocs } from "../../storybook/docs";
import { Button } from "../button";
import {
  DropdownMenu,
  DropdownMenuItem,
  DropdownMenuLabel,
} from "../dropdown-menu";
import {
  MapNavButton,
  MapPickerContent,
  MapPickerSettingsButton,
  MapPickerTrigger,
} from "./map-picker";

const meta = {
  title: "Map Picker",
  ...componentStoryMeta(
    "Dropdown trigger for switching maps (sits beside the Curolia brand in the main toolbar).",
    "Wrap in `DropdownMenu`; pair `MapPickerTrigger` with `MapPickerContent`.",
  ),
  component: MapPickerTrigger,
} satisfies Meta<typeof MapPickerTrigger>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {
  parameters: storyDocs("Active map with emoji and name."),
  render: () => (
    <DropdownMenu>
      <MapPickerTrigger
        mapEmoji="🗺️"
        mapName="Summer trip"
        aria-label="Select map"
      />
      <MapPickerContent>
        <DropdownMenuLabel>Maps</DropdownMenuLabel>
        <DropdownMenuItem>Personal</DropdownMenuItem>
        <DropdownMenuItem>Summer trip</DropdownMenuItem>
        <DropdownMenuItem>New map…</DropdownMenuItem>
      </MapPickerContent>
    </DropdownMenu>
  ),
};

export const MapNav: Story = {
  parameters: storyDocs(
    "Pill back-to-map control for stack pages on narrow viewports.",
  ),
  render: () => (
    <MapNavButton
      mapEmoji="🗺️"
      mapName="Summer trip"
      onClick={() => undefined}
    />
  ),
};

export const LongName: Story = {
  parameters: storyDocs("Long map names truncate inside the pill."),
  render: () => (
    <DropdownMenu>
      <MapPickerTrigger
        mapEmoji="🏕️"
        mapName="Vanlife Europe 2026 — west coast"
        aria-label="Select map"
      />
      <MapPickerContent>
        <Button variant="ghost" size="sm">
          …
        </Button>
      </MapPickerContent>
    </DropdownMenu>
  ),
};

export const FullDensity: Story = {
  parameters: {
    ...storyDocs(
      '`density="full"` always shows the map name, even on small viewports (mobile app toolbar).',
    ),
    viewport: { defaultViewport: "mobile1" },
  },
  render: () => (
    <DropdownMenu>
      <MapPickerTrigger
        density="full"
        mapEmoji="🗺️"
        mapName="Summer trip"
        aria-label="Select map"
      />
      <MapPickerContent>
        <DropdownMenuItem>Summer trip</DropdownMenuItem>
      </MapPickerContent>
    </DropdownMenu>
  ),
};

export const WithSettings: Story = {
  parameters: storyDocs(
    "A gear right of the name opens the map's settings. `surfaceTone` names the brightness of the map behind it, so that it stands out in either theme.",
  ),
  render: () => (
    <div style={{ display: "flex" }}>
      {(["light", "dark"] as const).map((tone) => (
        <div
          key={tone}
          style={{
            display: "flex",
            alignItems: "center",
            gap: "0.25rem",
            padding: "1rem",
            background: tone === "light" ? "#f8f4f0" : "#26331f",
          }}
        >
          <DropdownMenu>
            <MapPickerTrigger
              mapEmoji="🗺️"
              mapName="Summer trip"
              density="full"
              aria-label="Select map"
            />
          </DropdownMenu>
          <MapPickerSettingsButton
            surfaceTone={tone}
            aria-label={`Settings on a ${tone} map`}
          />
        </div>
      ))}
    </div>
  ),
};
