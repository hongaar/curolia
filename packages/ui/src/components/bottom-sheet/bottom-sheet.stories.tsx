import type { Meta, StoryObj } from "@storybook/react";
import { X } from "lucide-react";
import { useState } from "react";

import { componentStoryMeta, storyDocs } from "../../storybook/docs";
import { Button } from "../button";
import { CardAction, CardContent, CardHeader, CardTitle } from "../card";
import { BottomSheet } from "./bottom-sheet";
import type { BottomSheetSnapPoint } from "./bottom-sheet-drag";

const meta = {
  title: "Bottom sheet",
  ...componentStoryMeta(
    "Draggable mobile bottom sheet that rests at a list of snap points.",
    "Drag the handle up to expand, down to collapse or dismiss. On a touch screen a swipe down anywhere on the content does the same while the content is scrolled to its top; mark a control that has a drag of its own with `data-bottom-sheet-no-drag`. `snapPoints` sets the heights it rests at. Browser back closes the sheet when `syncHistoryBack` is enabled.",
  ),
  component: BottomSheet,
} satisfies Meta<typeof BottomSheet>;

export default meta;
type Story = StoryObj<typeof meta>;

const twoSnapPoints: BottomSheetSnapPoint[] = [
  { fraction: 0.7, maxPx: 448 },
  { fraction: 1 },
];

const threeSnapPoints: BottomSheetSnapPoint[] = [
  { fraction: 1 / 3 },
  { fraction: 2 / 3 },
  { fraction: 1 },
];

function DemoSheet({ snapPoints }: { snapPoints: BottomSheetSnapPoint[] }) {
  const [open, setOpen] = useState(false);

  return (
    <>
      <Button variant="outline" onClick={() => setOpen(true)}>
        Open bottom sheet
      </Button>
      <BottomSheet
        open={open}
        onOpenChange={setOpen}
        title="Example sheet"
        snapPoints={snapPoints}
      >
        <div style={{ padding: "0 1rem 1.5rem" }}>
          <p style={{ marginTop: 0 }}>
            Drag the handle to expand this sheet or pull down to close it.
          </p>
          {Array.from({ length: 40 }, (_, index) => (
            <p key={index}>Scrollable body content line {index + 1}.</p>
          ))}
        </div>
      </BottomSheet>
    </>
  );
}

export const Default: Story = {
  parameters: storyDocs("Interactive sheet with history-backed dismissal."),
  render: () => <DemoSheet snapPoints={twoSnapPoints} />,
};

export const ThreeSnapPoints: Story = {
  parameters: storyDocs(
    "Opens at a third of the screen, then drags to two thirds and full height.",
  ),
  render: () => <DemoSheet snapPoints={threeSnapPoints} />,
};

function CardHeaderCloseDemo() {
  const [open, setOpen] = useState(false);

  return (
    <>
      <Button variant="outline" onClick={() => setOpen(true)}>
        Open bottom sheet
      </Button>
      <BottomSheet
        open={open}
        onOpenChange={setOpen}
        title="Pin details"
        overlay="none"
        containBody
        snapPoints={twoSnapPoints}
      >
        <CardHeader>
          <CardTitle>Sirtaki</CardTitle>
          <CardAction>
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              aria-label="Close"
              onClick={() => setOpen(false)}
            >
              <X />
            </Button>
          </CardAction>
        </CardHeader>
        <CardContent>
          <p style={{ marginTop: 0 }}>
            Focus the close button — the ring should not clip against the sheet
            edge.
          </p>
          {Array.from({ length: 8 }, (_, index) => (
            <p key={index}>Scrollable body content line {index + 1}.</p>
          ))}
        </CardContent>
      </BottomSheet>
    </>
  );
}

export const CardHeaderClose: Story = {
  parameters: storyDocs(
    "Card header with a trailing close control inside the sheet body inset.",
  ),
  render: () => <CardHeaderCloseDemo />,
};
