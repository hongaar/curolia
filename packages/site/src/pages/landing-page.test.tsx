import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { describe, expect, it } from "vitest";

import {
  homePage as landingContent,
  landingPages,
  siteContent,
} from "../content/site-content";
import { LandingPage, pageClosing } from "./landing-page";

function renderLanding() {
  return render(
    <MemoryRouter>
      <LandingPage />
    </MemoryRouter>,
  );
}

describe("LandingPage", () => {
  it("shows the hero and every section from the content file", () => {
    renderLanding();
    expect(
      screen.getByRole("heading", {
        level: 1,
        name: landingContent.hero.title,
      }),
    ).toBeTruthy();
    for (const section of landingContent.sections) {
      expect(
        screen.getByRole("heading", { level: 2, name: section.title }),
      ).toBeTruthy();
    }
  });

  it("alternates the side of the text from section to section", () => {
    const { container } = renderLanding();
    landingContent.sections.forEach((section, index) => {
      // A story on a full-width photo keeps its text on the left.
      if (section.kind === "story" && section.backdrop) return;
      const element = container.querySelector(`#${section.id}`);
      expect(/textLeft/.test(element?.className ?? "")).toBe(index % 2 === 1);
    });
  });

  it("names only plugins that have a logo", () => {
    renderLanding();
    for (const name of ["Google Maps", "Polarsteps", "Spotify", "Comments"]) {
      expect(screen.getByText(name)).toBeTruthy();
    }
    expect(screen.queryByText("Last.fm")).toBeNull();
  });

  it("links every audience to its page", () => {
    renderLanding();
    for (const item of landingContent.explorers?.items ?? []) {
      const links = screen.getAllByRole("link", { name: item.title });
      expect(links.some((link) => link.getAttribute("href") === item.to)).toBe(
        true,
      );
    }
  });
});

describe("pages for one kind of visitor", () => {
  const audiencePages = landingPages.filter((page) => page.path !== "/");

  it.each(audiencePages.map((page) => [page.path, page] as const))(
    "%s shows its title, sections and stops",
    (_path, page) => {
      render(
        <MemoryRouter>
          <LandingPage page={page} />
        </MemoryRouter>,
      );
      expect(
        screen.getByRole("heading", { level: 1, name: page.hero.title }),
      ).toBeTruthy();
      for (const section of page.sections) {
        expect(
          screen.getByRole("heading", { level: 2, name: section.title }),
        ).toBeTruthy();
        if (section.kind === "steps") {
          for (const step of section.steps) {
            expect(screen.getByText(step.title)).toBeTruthy();
          }
        }
        if (section.kind === "sources") {
          for (const item of section.items) {
            expect(screen.getByText(item.text)).toBeTruthy();
          }
        }
      }
    },
  );
});

describe("photo credits", () => {
  const show = (path: string) =>
    render(
      <MemoryRouter>
        <LandingPage page={landingPages.find((page) => page.path === path)} />
      </MemoryRouter>,
    );

  it("link to the photographers of a page with Unsplash photos", () => {
    show("/for/food");
    expect(
      screen.getByRole("link", { name: "Jay Wennington" }).getAttribute("href"),
    ).toBe("https://unsplash.com/@jaywennington");
  });

  it("are left out on a page with only our own photos", () => {
    show("/for/hiking");
    expect(screen.queryByText(/Unsplash/)).toBeNull();
  });
});

describe("pageClosing", () => {
  const shared = siteContent.closing;

  it("uses the shared end of the page when a page has none", () => {
    expect(pageClosing(shared)).toEqual(shared);
  });

  it("replaces only the parts a page fills in", () => {
    const cta = { ...shared.cta, title: "Another question?" };
    const closing = pageClosing(shared, { cta, photo: { src: "", alt: "" } });
    expect(closing.cta.title).toBe("Another question?");
    expect(closing.photo).toEqual(shared.photo);
    expect(closing.openSource).toEqual(shared.openSource);
  });
});
