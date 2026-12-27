import { renderHook } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";

import { useStableCallback } from "./use-stable-callback";

describe("useStableCallback", () => {
  it("keeps its identity and calls the latest handler", () => {
    const first = vi.fn();
    const second = vi.fn();
    const { result, rerender } = renderHook(
      ({ handler }) => useStableCallback(handler),
      { initialProps: { handler: first } },
    );
    const callback = result.current;

    rerender({ handler: second });

    expect(result.current).toBe(callback);
    callback("pin-1");
    expect(first).not.toHaveBeenCalled();
    expect(second).toHaveBeenCalledWith("pin-1");
  });

  it("does nothing without a handler", () => {
    const { result } = renderHook(() => useStableCallback(undefined));
    expect(() => result.current()).not.toThrow();
  });
});
