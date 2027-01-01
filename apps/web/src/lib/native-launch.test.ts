import { finishLaunchWhenReady } from "@/lib/native-launch";
import { expectNativeScreen } from "@/lib/native-screen";
import { afterEach, beforeEach, expect, it, vi } from "vitest";

beforeEach(() => vi.useFakeTimers());
afterEach(() => vi.useRealTimers());

it("waits for the first screen, also for a native one on its way", () => {
  const ready = vi.fn(async () => {});
  const root = document.createElement("div");
  finishLaunchWhenReady(root, { ready });
  vi.advanceTimersByTime(500);
  expect(ready).not.toHaveBeenCalled();

  root.append("page");
  const arrived = expectNativeScreen();
  vi.advanceTimersByTime(500);
  expect(ready).not.toHaveBeenCalled();

  arrived();
  vi.advanceTimersByTime(500);
  expect(ready).toHaveBeenCalledTimes(1);
});
