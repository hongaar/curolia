import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { DropdownMenuItem } from "../dropdown-menu";
import { PhotoGridThumb } from "../photo-grid";
import { PhotoGridMenu } from "./photo-grid-menu";

describe("photo-grid-menu", () => {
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
});
