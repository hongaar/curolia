import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { expect, it } from "vitest";

import {
  ContactPageContent,
  DeleteAccountInfoPageContent,
  OpenSourceMindsetPageContent,
  PrivacyPolicyPageContent,
  TermsPageContent,
} from "./text-pages";

it.each([
  [PrivacyPolicyPageContent, "Privacy Policy"],
  [TermsPageContent, "Terms and Conditions"],
  [OpenSourceMindsetPageContent, "Open source at Curolia"],
  [DeleteAccountInfoPageContent, "Delete your Curolia account"],
  [ContactPageContent, "Get in touch"],
])("%o shows its text", (Page, title) => {
  render(
    <MemoryRouter>
      <Page />
    </MemoryRouter>,
  );
  expect(
    screen.getByRole("heading", { level: 1, name: title }),
  ).toBeInTheDocument();
  // Markdown that is not drawn would show up as its own signs.
  expect(document.body.textContent).not.toMatch(/\*\*|\]\(|##/);
});
