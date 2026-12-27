import { Dialog, DialogContent, DialogTitle } from "@curolia/ui/dialog";
import { PinPhotoLightbox } from "@curolia/ui/pin-photo-lightbox";
import { act, render, waitFor } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";

import { dismissTopOverlay } from "./dismiss-top-overlay";

const items = [{ id: "a", url: "https://example.com/a.jpg" }];

describe("dismissTopOverlay", () => {
  it("does nothing when the page has no overlay", () => {
    expect(dismissTopOverlay()).toBe(false);
  });

  it("closes a dialog", () => {
    const onOpenChange = vi.fn();
    render(
      <Dialog open onOpenChange={onOpenChange}>
        <DialogContent>
          <DialogTitle>Title</DialogTitle>
        </DialogContent>
      </Dialog>,
    );
    act(() => expect(dismissTopOverlay()).toBe(true));
    expect(onOpenChange.mock.calls[0]?.[0]).toBe(false);
  });

  it("closes only the photo when it covers a dialog", async () => {
    const onDialogOpenChange = vi.fn();
    const onPhotoOpenChange = vi.fn();
    render(
      <Dialog open onOpenChange={onDialogOpenChange}>
        <DialogContent>
          <DialogTitle>Title</DialogTitle>
          <PinPhotoLightbox
            open
            onOpenChange={onPhotoOpenChange}
            items={items}
          />
        </DialogContent>
      </Dialog>,
    );
    act(() => expect(dismissTopOverlay()).toBe(true));
    await waitFor(() => expect(onPhotoOpenChange).toHaveBeenCalledWith(false));
    expect(onDialogOpenChange).not.toHaveBeenCalled();
  });
});
