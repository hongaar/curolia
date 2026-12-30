import type { Meta, StoryObj } from "@storybook/react";
import { ImageIcon, Star, Trash2 } from "lucide-react";
import { useState } from "react";
import { componentStoryMeta, storyDocs } from "../../storybook/docs";
import { StoryFrame } from "../../storybook/story-frame";
import { DropdownMenuItem, DropdownMenuSeparator } from "../dropdown-menu";
import { PhotoGrid, PhotoGridBadge, PhotoGridThumb } from "../photo-grid";
import { PhotoGridMenu } from "./photo-grid-menu";

const meta = {
  title: "Photo Grid Menu",
  ...componentStoryMeta(
    `Overflow menu for one photo in a photo grid.`,
    `Pass it as the \`menu\` of a \`PhotoGridThumb\`, with \`DropdownMenuItem\` children.`,
  ),
  component: PhotoGridMenu,
} satisfies Meta;

export default meta;
type Story = StoryObj;

export const WithControls: Story = {
  parameters: storyDocs(
    "Drag handle, overflow menu, and badges. The controls show on hover, and always on touch screens. One tile shows two badges.",
  ),
  render: function Render() {
    const [coverId, setCoverId] = useState("b");
    const [items, setItems] = useState([
      { id: "a", label: "Sunset", color: "#f4a261" },
      { id: "b", label: "Harbor", color: "#2a9d8f" },
      { id: "c", label: "Street", color: "#264653" },
      { id: "d", label: "Cafe", color: "#e9c46a" },
      { id: "e", label: "Park", color: "#457b9d" },
    ]);

    return (
      <StoryFrame width="md">
        <PhotoGrid
          items={items}
          getItemId={(item) => item.id}
          onReorder={setItems}
          renderItem={(item, { dragHandle }) => (
            <PhotoGridThumb
              dragHandle={dragHandle}
              badges={
                <>
                  {coverId === item.id ? (
                    <PhotoGridBadge icon={<Star fill="currentColor" />}>
                      Cover
                    </PhotoGridBadge>
                  ) : null}
                  {item.id === "b" ? (
                    <PhotoGridBadge icon={<ImageIcon />}>
                      Featured
                    </PhotoGridBadge>
                  ) : null}
                </>
              }
              menu={
                <PhotoGridMenu>
                  <DropdownMenuItem onClick={() => setCoverId(item.id)}>
                    <Star aria-hidden />
                    Use as cover
                  </DropdownMenuItem>
                  <DropdownMenuSeparator />
                  <DropdownMenuItem
                    variant="destructive"
                    onClick={() =>
                      setItems((prev) => prev.filter((p) => p.id !== item.id))
                    }
                  >
                    <Trash2 aria-hidden />
                    Remove photo
                  </DropdownMenuItem>
                </PhotoGridMenu>
              }
            >
              <div
                style={{
                  display: "grid",
                  placeItems: "center",
                  width: "100%",
                  height: "100%",
                  background: item.color,
                  color: "white",
                  fontSize: "0.75rem",
                  fontWeight: 600,
                }}
              >
                {item.label}
              </div>
            </PhotoGridThumb>
          )}
        />
      </StoryFrame>
    );
  },
};
