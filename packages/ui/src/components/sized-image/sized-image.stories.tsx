import type { Meta, StoryObj } from "@storybook/react";

import { componentStoryMeta, storyDocs } from "../../storybook/docs";
import { StoryFrame } from "../../storybook/story-frame";
import { SizedImage } from "./sized-image";

const meta = {
  title: "Sized image",
  ...componentStoryMeta(
    "An image in one of the app's fixed sizes instead of as it was uploaded.",
    "Use it for every stored image. Pass the original address as `src` and the `size` that fits the place. The app says how images are resized with `setImageResizer`; Storybook has no resizer, so every size shows the original here.",
  ),
  component: SizedImage,
  decorators: [
    (Story) => (
      <StoryFrame width="sm">
        <Story />
      </StoryFrame>
    ),
  ],
  args: {
    src: "https://images.unsplash.com/photo-1469854523086-cc02fe5d8800?w=800&q=80&auto=format&fit=crop",
    size: "medium",
    alt: "Car on a desert road",
    width: 320,
  },
} satisfies Meta<typeof SizedImage>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

export const Small: Story = {
  parameters: storyDocs("For markers, avatars and lists."),
  args: { size: "small", width: 96 },
};
