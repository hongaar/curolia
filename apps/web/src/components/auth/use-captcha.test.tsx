import { act, renderHook } from "@testing-library/react";
import { useImperativeHandle, type Ref } from "react";
import { render } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

const widget = vi.hoisted(() => ({
  getResponsePromise: vi.fn(),
  reset: vi.fn(),
  onNeedsClick: (() => {}) as (needsClick: boolean) => void,
}));

vi.mock("./captcha-widget", () => ({
  default: function MockWidget({
    ref,
    onNeedsClick,
  }: {
    ref: Ref<unknown>;
    onNeedsClick: (needsClick: boolean) => void;
  }) {
    useImperativeHandle(ref, () => widget);
    widget.onNeedsClick = onNeedsClick;
    return <div data-testid="captcha" />;
  },
}));

import { useCaptcha } from "./use-captcha";

async function setup() {
  const { result } = renderHook(() => useCaptcha());
  const view = render(<>{result.current.captcha}</>);
  if (import.meta.env.VITE_TURNSTILE_SITE_KEY) {
    await view.findByTestId("captcha");
  }
  return result.current;
}

describe("useCaptcha", () => {
  beforeEach(() => {
    widget.getResponsePromise.mockReset();
    widget.reset.mockReset();
    vi.stubEnv("VITE_TURNSTILE_SITE_KEY", "site-key");
  });
  afterEach(() => vi.unstubAllEnvs());

  it("passes a token along and asks for a new one afterwards", async () => {
    widget.getResponsePromise.mockResolvedValue("token");
    const { withCaptcha } = await setup();
    const request = vi.fn().mockResolvedValue({ error: null });
    await act(() => withCaptcha(request));
    expect(request).toHaveBeenCalledWith("token");
    expect(widget.reset).toHaveBeenCalledOnce();
  });

  it("sends nothing when the check fails", async () => {
    widget.getResponsePromise.mockRejectedValue(new Error("Timeout"));
    const { withCaptcha } = await setup();
    const request = vi.fn();
    const result = await withCaptcha(request);
    expect(request).not.toHaveBeenCalled();
    expect(result).toEqual({ error: expect.any(Error) });
    expect(widget.reset).toHaveBeenCalledOnce();
  });

  it("says when Cloudflare wants a click, until the request is on its way", async () => {
    const { result } = renderHook(() => useCaptcha());
    const view = render(<>{result.current.captcha}</>);
    await view.findByTestId("captcha");
    expect(result.current.needsClick).toBe(false);
    act(() => widget.onNeedsClick(true));
    expect(result.current.needsClick).toBe(true);
    widget.getResponsePromise.mockResolvedValue("token");
    await act(() =>
      result.current.withCaptcha(vi.fn().mockResolvedValue({ error: null })),
    );
    expect(result.current.needsClick).toBe(false);
  });

  it("is off without a site key", async () => {
    vi.stubEnv("VITE_TURNSTILE_SITE_KEY", "");
    const { captcha, withCaptcha } = await setup();
    const request = vi.fn().mockResolvedValue({ error: null });
    await withCaptcha(request);
    expect(captcha).toBeNull();
    expect(request).toHaveBeenCalledWith(undefined);
  });
});
