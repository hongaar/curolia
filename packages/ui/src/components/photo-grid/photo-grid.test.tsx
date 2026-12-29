import { fireEvent, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { DropdownMenuItem } from "../dropdown-menu";
import {
  PhotoGrid,
  PhotoGridMenu,
  PhotoGridPickerTile,
  PhotoGridThumb,
} from "./photo-grid";

describe("photo-grid", () => {
  it("renders static children", () => {
    render(
      <PhotoGrid>
        <PhotoGridThumb>Photo</PhotoGridThumb>
      </PhotoGrid>,
    );
    expect(document.body).toBeTruthy();
  });

  it("renders sortable items", () => {
    render(
      <PhotoGrid
        items={[{ id: "a" }]}
        getItemId={(item) => item.id}
        onReorder={() => {}}
        renderItem={() => <PhotoGridThumb>Photo</PhotoGridThumb>}
      />,
    );
    expect(document.body).toBeTruthy();
  });

  describe("reordering", () => {
    /** Three 100px tiles in a row, with the handles jsdom needs to drag them. */
    function setup() {
      const onReorder = vi.fn();
      const { container } = render(
        <PhotoGrid
          items={["a", "b", "c"]}
          getItemId={(id) => id}
          onReorder={onReorder}
          renderItem={(id, { dragHandle }) => (
            <PhotoGridThumb dragHandle={dragHandle}>{id}</PhotoGridThumb>
          )}
        />,
      );
      const tiles = container.querySelector(
        '[data-slot="photo-grid"]',
      )!.children;
      Array.from(tiles).forEach((tile, i) => {
        tile.getBoundingClientRect = () => new DOMRect(i * 100, 0, 100, 100);
      });
      const handles = screen.getAllByRole("button", {
        name: "Drag to reorder",
      });
      for (const handle of handles) handle.setPointerCapture = vi.fn();
      return { onReorder, handle: handles[0]! };
    }

    const at = (clientX: number) => ({
      pointerId: 1,
      pointerType: "touch",
      button: 0,
      clientX,
      clientY: 50,
    });

    it("moves a photo to where the pointer lets go", () => {
      const { onReorder, handle } = setup();
      fireEvent.pointerDown(handle, at(20));
      fireEvent.pointerMove(handle, at(250));
      fireEvent.pointerUp(handle, at(250));
      expect(onReorder).toHaveBeenCalledExactlyOnceWith(["b", "c", "a"]);
    });

    it("changes nothing when dropped outside or cancelled", () => {
      const { onReorder, handle } = setup();
      fireEvent.pointerDown(handle, at(20));
      fireEvent.pointerMove(handle, at(900));
      fireEvent.pointerUp(handle, at(900));
      fireEvent.pointerDown(handle, at(20));
      fireEvent.pointerMove(handle, at(250));
      fireEvent.pointerCancel(handle, at(250));
      expect(onReorder).not.toHaveBeenCalled();
    });
  });

  it("opens the photo menu", async () => {
    const user = userEvent.setup();
    const onClick = vi.fn();
    render(
      <PhotoGridThumb
        menu={
          <PhotoGridMenu>
            <DropdownMenuItem onClick={onClick}>Use as cover</DropdownMenuItem>
          </PhotoGridMenu>
        }
      >
        Photo
      </PhotoGridThumb>,
    );
    await user.click(screen.getByRole("button", { name: "Photo options" }));
    await user.click(
      await screen.findByRole("menuitem", { name: "Use as cover" }),
    );
    expect(onClick).toHaveBeenCalledOnce();
  });

  it("picker tile toggles via click", async () => {
    const user = userEvent.setup();
    const onSelect = vi.fn();
    render(
      <PhotoGridPickerTile
        src="https://example.com/photo.jpg"
        alt="Test"
        selected={false}
        onSelect={onSelect}
      />,
    );
    const button = screen.getByRole("button", { name: "Test" });
    expect(button).toHaveAttribute("aria-pressed", "false");
    await user.click(button);
    expect(onSelect).toHaveBeenCalledOnce();
  });
});
