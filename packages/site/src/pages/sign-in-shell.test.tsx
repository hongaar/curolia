import { render, screen } from "@testing-library/react";
import { Link, MemoryRouter } from "react-router-dom";
import { describe, expect, it } from "vitest";

import { homePage, landingPages } from "../content/site-content";
import { LandingPage } from "./landing-page";
import { useSignInLink } from "./landing-theme";
import { SignInShell } from "./sign-in-shell";

function signInHrefs() {
  return screen
    .getAllByRole("link")
    .map((link) => link.getAttribute("href") ?? "")
    .filter((href) => /^\/(login|signup)\b/.test(href));
}

function FormLink() {
  return <Link to={useSignInLink()("/login?tab=signup")}>Form link</Link>;
}

function renderSignIn(address: string) {
  const { container } = render(
    <MemoryRouter initialEntries={[address]}>
      <SignInShell>
        <FormLink />
      </SignInShell>
    </MemoryRouter>,
  );
  return {
    theme: container.querySelector("[data-theme]")?.getAttribute("data-theme"),
    link: screen.getByText("Form link").getAttribute("href"),
  };
}

// Read from the files, because the content editor decides which page has which look.
const themed = landingPages.filter(
  (page) => page.theme && page.theme !== "map",
);

describe("the look of the sign in pages", () => {
  it("is named by every sign in link of a landing page with its own look", () => {
    render(
      <MemoryRouter>
        <LandingPage page={{ ...homePage, path: "/for/x", theme: "coast" }} />
      </MemoryRouter>,
    );
    const hrefs = signInHrefs();
    expect(hrefs.length).toBeGreaterThan(3);
    for (const href of hrefs) expect(href).toMatch(/\?from=\/for\/x$/);
  });

  it("is not named by pages with the main look", () => {
    render(
      <MemoryRouter>
        <LandingPage page={{ ...homePage, theme: "map" }} />
      </MemoryRouter>,
    );
    for (const href of signInHrefs()) expect(href).not.toContain("from=");
  });

  it.each(themed.map((page) => [page.path, page.theme]))(
    "is the one %s has in its content file",
    (path, theme) => {
      expect(renderSignIn(`/login?from=${path}`)).toEqual({
        theme,
        link: `/login?tab=signup&from=${path}`,
      });
    },
  );

  it.each(["/login", "/login?from=/for/nowhere", "/login?from=//evil.example"])(
    "is the main one at %s",
    (address) => {
      expect(renderSignIn(address)).toEqual({
        theme: undefined,
        link: "/login?tab=signup",
      });
    },
  );
});
