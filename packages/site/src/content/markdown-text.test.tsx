import { render, screen, within } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { describe, expect, it, vi } from "vitest";

import { MarkdownText } from "./markdown-text";

function draw(text: string | undefined, props = {}) {
  return render(
    <MemoryRouter>
      <MarkdownText text={text} {...props} />
    </MemoryRouter>,
  );
}

describe("MarkdownText", () => {
  it("draws headings as sections with paragraphs and lists", () => {
    draw(
      "Intro\non two lines.\n\n## First\n\nBefore:\n- one\n- two\n  more\n\n* three\n\n## Second\n\nEnd.",
    );
    expect(screen.getByText("Intro on two lines.")).toBeInTheDocument();
    const first = screen.getByRole("heading", { name: "First" }).parentElement!;
    expect(
      within(first)
        .getAllByRole("listitem")
        .map((item) => item.textContent),
    ).toEqual(["one", "two more", "three"]);
    expect(within(first).queryByText("End.")).toBeNull();
  });

  it("draws bold, italic, links and escaped characters", () => {
    const { container } = draw(
      "**Bold [link](https://example.com/a_b_c)**, *one*, _two_, 2 \\* 3, snake_case_name",
    );
    expect(container.querySelector("strong a")).toHaveAttribute(
      "href",
      "https://example.com/a_b_c",
    );
    expect(
      [...container.querySelectorAll("em")].map((em) => em.textContent),
    ).toEqual(["one", "two"]);
    expect(container.textContent).toContain("2 * 3, snake_case_name");
  });

  it("opens other sites in a new tab, but not mail or our own pages", () => {
    draw("[a](https://example.com) [b](mailto:x@example.com) [c](/terms)");
    expect(screen.getByRole("link", { name: "a" })).toHaveAttribute(
      "target",
      "_blank",
    );
    for (const name of ["b", "c"]) {
      expect(screen.getByRole("link", { name })).not.toHaveAttribute("target");
    }
  });

  it("lets the About dialog handle links to its own pages", () => {
    const onNavigate = vi.fn();
    draw("[Privacy](/privacy)", { embedded: true, onNavigate });
    screen.getByRole("button", { name: "Privacy" }).click();
    expect(onNavigate).toHaveBeenCalledWith("privacy");
  });

  it("stays fast on text full of opening brackets", () => {
    const start = performance.now();
    draw("[".repeat(100_000));
    draw("[a](".repeat(50_000));
    expect(performance.now() - start).toBeLessThan(1000);
  });

  it("draws nothing for an empty field", () => {
    expect(draw(undefined).container).toBeEmptyDOMElement();
  });
});
