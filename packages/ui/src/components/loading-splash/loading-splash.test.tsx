import { act, render } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { CuroliaLoadingSplash, isLoadingSplashShown } from ".";

const logo = () => document.querySelector("img");
const wait = (ms: number) => act(() => vi.advanceTimersByTime(ms));

describe("CuroliaLoadingSplash", () => {
  beforeEach(() => {
    vi.useFakeTimers();
    // Away from the splash of the test before.
    vi.advanceTimersByTime(10_000);
  });
  afterEach(() => vi.useRealTimers());

  it("shows the logo only when the wait is long enough to notice", () => {
    render(<CuroliaLoadingSplash />);
    expect(logo()).toBeNull();
    wait(250);
    expect(logo()).not.toBeNull();
  });

  it("keeps the logo, and its pulse, when one splash follows another", () => {
    const { rerender } = render(<CuroliaLoadingSplash key="session" />);
    wait(600);
    rerender(<CuroliaLoadingSplash key="maps" />);
    expect(logo()?.style.animationDelay).toBe("-400ms");
  });

  it("does not wait again when a splash is replaced before its logo shows", () => {
    const { rerender } = render(<CuroliaLoadingSplash key="session" />);
    wait(150);
    rerender(<CuroliaLoadingSplash key="maps" />);
    expect(logo()).toBeNull();
    wait(60);
    expect(logo()).not.toBeNull();
  });

  it("starts anew for a later wait", () => {
    const first = render(<CuroliaLoadingSplash />);
    wait(600);
    expect(isLoadingSplashShown()).toBe(true);
    first.unmount();
    expect(isLoadingSplashShown()).toBe(false);
    wait(2000);
    render(<CuroliaLoadingSplash />);
    expect(logo()).toBeNull();
  });
});
