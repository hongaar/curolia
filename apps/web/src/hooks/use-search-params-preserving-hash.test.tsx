import { act, fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes, useLocation } from "react-router-dom";
import { describe, expect, it } from "vitest";

import {
  locationWithPreservedHash,
  useSearchParamsPreservingHash,
} from "./use-search-params-preserving-hash";

describe("locationWithPreservedHash", () => {
  it("keeps the pin hash when writing camera search params", () => {
    const params = new URLSearchParams("lat=1&lng=2&zoom=10");
    expect(
      locationWithPreservedHash("/joram/trip/blog", params, "#e2e-target-pin"),
    ).toEqual({
      pathname: "/joram/trip/blog",
      search: "?lat=1&lng=2&zoom=10",
      hash: "#e2e-target-pin",
    });
  });

  it("omits search when params are empty", () => {
    expect(
      locationWithPreservedHash(
        "/joram/trip/gallery",
        new URLSearchParams(),
        "",
      ),
    ).toEqual({
      pathname: "/joram/trip/gallery",
      search: "",
      hash: "",
    });
  });
});

function CameraIdleProbe() {
  const [, setSearchParams] = useSearchParamsPreservingHash();
  const location = useLocation();
  return (
    <div>
      <span data-testid="hash">{location.hash}</span>
      <span data-testid="search">{location.search}</span>
      <button
        type="button"
        onClick={() =>
          setSearchParams(
            (prev) => {
              const next = new URLSearchParams(prev);
              next.set("lat", "1");
              return next;
            },
            { replace: true },
          )
        }
      >
        sync camera
      </button>
    </div>
  );
}

describe("useSearchParamsPreservingHash", () => {
  it("keeps the fragment when search params change", () => {
    render(
      <MemoryRouter
        initialEntries={["/joram/trip/blog?zoom=10#e2e-target-pin"]}
      >
        <Routes>
          <Route path="/joram/trip/blog" element={<CameraIdleProbe />} />
        </Routes>
      </MemoryRouter>,
    );

    expect(screen.getByTestId("hash")).toHaveTextContent("#e2e-target-pin");
    fireEvent.click(screen.getByRole("button", { name: "sync camera" }));
    expect(screen.getByTestId("hash")).toHaveTextContent("#e2e-target-pin");
    expect(screen.getByTestId("search")).toHaveTextContent("lat=1");
  });

  it("applies a late update from an older render to the current params", () => {
    type Setter = ReturnType<typeof useSearchParamsPreservingHash>[1];
    const setters: Setter[] = [];
    function Probe() {
      const [, setSearchParams] = useSearchParamsPreservingHash();
      setters.push(setSearchParams);
      return <span data-testid="search">{useLocation().search}</span>;
    }
    const setParam = (setter: Setter, key: string, value: string) =>
      setter((prev) => {
        prev.set(key, value);
        return prev;
      });

    render(
      <MemoryRouter initialEntries={["/joram/trip/blog"]}>
        <Probe />
      </MemoryRouter>,
    );
    const staleSetter = setters[0]!;

    act(() => setParam(setters.at(-1)!, "pin", "target"));
    act(() => setParam(staleSetter, "lat", "1"));
    expect(screen.getByTestId("search")).toHaveTextContent("?pin=target&lat=1");

    act(() => {
      setParam(setters.at(-1)!, "pin", "other");
      setParam(setters.at(-1)!, "lat", "2");
    });
    expect(screen.getByTestId("search")).toHaveTextContent("?pin=other&lat=2");
  });
});
