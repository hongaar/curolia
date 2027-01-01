import { fireEvent, render, screen } from "@testing-library/react";
import { useState } from "react";
import { describe, expect, it } from "vitest";

import { PinDetailCover } from "./pin-detail-cover";

function Counter() {
  const [count, setCount] = useState(0);
  return (
    <button type="button" onClick={() => setCount(count + 1)}>
      Pressed {count}
    </button>
  );
}

describe("PinDetailCover", () => {
  it("keeps the state of its buttons when the pin gets a photo", () => {
    const { rerender } = render(
      <PinDetailCover photo={false} alt="Pin" actions={<Counter />} />,
    );
    fireEvent.click(screen.getByRole("button", { name: "Pressed 0" }));
    expect(screen.queryByRole("button", { name: "Open photo" })).toBeNull();

    rerender(
      <PinDetailCover photo src="/photo.jpg" alt="Pin" actions={<Counter />} />,
    );
    expect(screen.getByRole("button", { name: "Pressed 1" })).toBeDefined();
    expect(screen.getByRole("button", { name: "Open photo" })).toBeDefined();
  });

  it("shows the number of photos only when there are several", () => {
    const { container, rerender } = render(
      <PinDetailCover src="/photo.jpg" alt="Pin" photoCount={1} />,
    );
    expect(container.textContent).toBe("");
    rerender(<PinDetailCover src="/photo.jpg" alt="Pin" photoCount={4} />);
    expect(container.textContent).toBe("4");
    expect(
      screen.getByRole("button", { name: "Open photos (4)" }),
    ).toBeDefined();
  });
});
