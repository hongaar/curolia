import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { describe, expect, it } from "vitest";

import { OpenSourceLicensesPageContent } from "./licenses-page";

describe("OpenSourceLicensesPageContent", () => {
  it("lists the packages of every part of Curolia", () => {
    render(
      <MemoryRouter>
        <OpenSourceLicensesPageContent
          licenseLists={{
            website: "react",
            android: "okhttp",
            ios: "Capacitor",
            server: "postgres",
          }}
        />
      </MemoryRouter>,
    );
    for (const name of ["react", "okhttp", "Capacitor", "postgres"]) {
      expect(screen.getByText(name)).toBeTruthy();
    }
  });
});
