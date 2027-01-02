import { act, fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { afterEach, describe, expect, it, vi } from "vitest";

import homeFile from "../../content/pages/home.json";
import { CmsPreview } from "./cms-preview";

/** Stands in for the editor, which shows the page in a frame. */
function fakeEditor() {
  const ready: { message: unknown; port: MessagePort }[] = [];
  vi.stubGlobal("parent", {
    postMessage: (message: unknown, _origin: string, ports: MessagePort[]) => {
      ready.push({ message, port: ports[0] });
    },
  });
  return ready;
}

function nextMessage(port: MessagePort) {
  return new Promise<unknown>((resolve) => {
    port.onmessage = (event) => resolve(event.data);
  });
}

describe("CmsPreview", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("draws the draft the editor sends and answers its pings", async () => {
    const ready = fakeEditor();
    render(
      <MemoryRouter>
        <CmsPreview />
      </MemoryRouter>,
    );

    expect(ready).toHaveLength(1);
    expect(ready[0].message).toEqual({ type: "sveltia-cms:ready", version: 1 });
    const { port } = ready[0];

    await act(async () => {
      port.postMessage({
        type: "sveltia-cms:entry",
        version: 1,
        collection: "pages",
        data: {
          ...homeFile,
          hero: { ...homeFile.hero, title: "A title not saved yet" },
        },
      });
      await new Promise((resolve) => setTimeout(resolve, 20));
    });

    expect(
      screen.getByRole("heading", { level: 1, name: "A title not saved yet" }),
    ).toBeInTheDocument();
    // Photos named by their path in the repository get a real address.
    expect(
      screen.getByAltText(homeFile.hero.photo.alt).getAttribute("src"),
    ).not.toBe(homeFile.hero.photo.src);

    const answer = nextMessage(port);
    port.postMessage({ type: "sveltia-cms:ping" });
    expect(await answer).toEqual({ type: "sveltia-cms:pong" });
    port.close();
  });

  it("draws a text page", async () => {
    const ready = fakeEditor();
    vi.resetModules();
    const { CmsPreview: FreshPreview } = await import("./cms-preview");
    render(
      <MemoryRouter>
        <FreshPreview />
      </MemoryRouter>,
    );
    const { port } = ready[0];

    await act(async () => {
      port.postMessage({
        type: "sveltia-cms:entry",
        version: 1,
        collection: "texts",
        file: "terms",
        data: { title: "Terms", body: "## A draft section\n\nNot saved yet." },
      });
      await new Promise((resolve) => setTimeout(resolve, 20));
    });

    expect(
      screen.getByRole("heading", { level: 2, name: "A draft section" }),
    ).toBeInTheDocument();
    port.close();
  });

  it("draws a story on a landing page and on its own page", async () => {
    const ready = fakeEditor();
    // Browsers now answer with a promise.
    vi.stubGlobal("scrollTo", () => Promise.resolve());
    vi.resetModules();
    const { CmsPreview: FreshPreview } = await import("./cms-preview");
    render(
      <MemoryRouter>
        <FreshPreview />
      </MemoryRouter>,
    );
    const { port } = ready[0];
    const send = (body: string) =>
      act(async () => {
        port.postMessage({
          type: "sveltia-cms:entry",
          version: 1,
          collection: "stories",
          slug: "safari-on-the-savannah",
          data: {
            title: "A draft story",
            when: "Today",
            paragraphs: ["The short text."],
            prints: [],
            body,
          },
        });
        await new Promise((resolve) => setTimeout(resolve, 20));
      });
    await send("The long text.");

    expect(screen.getByText("The short text.")).toBeInTheDocument();
    expect(screen.queryByText("The long text.")).toBeNull();

    fireEvent.click(screen.getByRole("link", { name: "Full page" }));
    expect(screen.getByText("The long text.")).toBeInTheDocument();
    expect(screen.queryByText("The short text.")).toBeNull();

    // Typing on does not go back to the short form, nor does a link leave it.
    await send("The long text, changed.");
    fireEvent.click(screen.getByRole("link", { name: /^Next:/ }));
    expect(screen.getByText("The long text, changed.")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("link", { name: "Landing page" }));
    fireEvent.click(screen.getByRole("link", { name: "Read the whole story" }));
    expect(screen.getByText("The long text, changed.")).toBeInTheDocument();
    port.close();
  });
});
