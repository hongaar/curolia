import { act, fireEvent, render, waitFor } from "@testing-library/react";
import { useState } from "react";
import { beforeEach, describe, expect, it, vi } from "vitest";

import { BottomSheet } from "../bottom-sheet";
import { PinPhotoLightbox } from "./pin-photo-lightbox";

function Lightbox() {
  const [open, setOpen] = useState(true);
  return (
    <PinPhotoLightbox
      open={open}
      onOpenChange={setOpen}
      items={[{ id: "a", url: "https://example.com/a.jpg" }]}
    />
  );
}

const lightbox = () => document.querySelector('[data-slot="photo-lightbox"]');

describe("PinPhotoLightbox history", () => {
  beforeEach(() => {
    window.history.replaceState({ page: true }, "");
  });

  it("closes on browser back and stays on the page", async () => {
    render(<Lightbox />);
    expect(lightbox()).toBeTruthy();
    act(() => window.history.back());
    await waitFor(() => expect(lightbox()).toBeNull());
    expect(window.history.state).toEqual({ page: true });
  });

  it("removes its history entry when closed with Escape", async () => {
    render(<Lightbox />);
    fireEvent.keyDown(window, { key: "Escape" });
    await waitFor(() => expect(lightbox()).toBeNull());
    expect(window.history.state).toEqual({ page: true });
  });

  it("leaves the bottom sheet underneath open", async () => {
    const onSheetOpenChange = vi.fn();
    render(
      <BottomSheet open onOpenChange={onSheetOpenChange} title="Pin">
        <Lightbox />
      </BottomSheet>,
    );
    // The router replaces the state, and with it our markers, on URL updates.
    window.history.replaceState({ idx: 0 }, "");
    act(() => window.history.back());
    await waitFor(() => expect(lightbox()).toBeNull());
    expect(onSheetOpenChange).not.toHaveBeenCalled();

    act(() => window.history.back());
    await waitFor(() => expect(onSheetOpenChange).toHaveBeenCalledWith(false));
  });
});
