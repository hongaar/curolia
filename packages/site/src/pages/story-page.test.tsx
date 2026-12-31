import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { describe, expect, it } from "vitest";

import { landingPages, storyAt, storyPaths } from "../content/site-content";
import { StoryPage } from "./story-page";

function renderStory(name: string) {
  return render(
    <MemoryRouter>
      <StoryPage name={name} />
    </MemoryRouter>,
  );
}

describe("StoryPage", () => {
  it("gives every story an address", () => {
    expect(storyPaths).toContain("/stories/safari-on-the-savannah");
    for (const path of storyPaths) {
      expect(storyAt(path.slice("/stories/".length))).toBeTruthy();
    }
  });

  it("shows the whole story, with its headings as quotes", () => {
    renderStory("safari-on-the-savannah");
    const story = storyAt("safari-on-the-savannah")!;
    expect(
      screen.getByRole("heading", { level: 1, name: story.title }),
    ).toBeTruthy();
    expect(screen.getByText(/said goodbye to our faithful RAV4/)).toBeTruthy();
    expect(
      screen.getByRole("heading", { level: 2, name: /mother elephant/ }),
    ).toBeTruthy();
  });

  it("falls back to the short text for a story without a body", () => {
    const name = storyPaths
      .map((path) => path.slice("/stories/".length))
      .find((candidate) => !storyAt(candidate)?.body);
    if (!name) return;
    renderStory(name);
    expect(screen.getByText(storyAt(name)!.paragraphs[0]!)).toBeTruthy();
  });

  it("shows nothing for an unknown story", () => {
    const { container } = renderStory("no-such-story");
    expect(container.innerHTML).toBe("");
  });

  it("links a story with a body to its own page", () => {
    const links = landingPages.flatMap((page) =>
      page.sections.flatMap((section) =>
        section.kind === "story" && section.link ? [section.link.to] : [],
      ),
    );
    expect(links).toContain("/stories/safari-on-the-savannah");
  });
});
