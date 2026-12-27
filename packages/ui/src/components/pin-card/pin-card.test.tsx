import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { describe, expect, it } from "vitest";

import { PinCard } from "./pin-card";

describe("PinCard", () => {
  it("renders title and links to pin detail", () => {
    render(
      <MemoryRouter>
        <PinCard to="/me/trip/pin/cafe" title="Café stop" dateLabel="Jun 1" />
      </MemoryRouter>,
    );
    expect(screen.getByRole("link", { name: /café stop/i })).toHaveAttribute(
      "href",
      "/me/trip/pin/cafe",
    );
  });

  it("keeps the full labels in the accessible name next to compact ones", () => {
    render(
      <MemoryRouter>
        <PinCard
          to="/me/trip/pin/cafe"
          title="Café stop"
          dateLabel="1 June 2026"
          dateLabelCompact="1 Jun 2026"
          photoCountLabel="8 photos"
          photoCountLabelCompact={8}
        />
      </MemoryRouter>,
    );
    const link = screen.getByRole("link", { name: /1 June 2026.*8 photos/ });
    expect(link).not.toHaveAccessibleName(/1 Jun 2026/);
  });
});
