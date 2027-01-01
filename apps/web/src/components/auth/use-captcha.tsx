/* eslint-disable react-refresh/only-export-components -- The hook owns the lazy widget */
import type { TurnstileInstance } from "@marsidev/react-turnstile";
import {
  lazy,
  Suspense,
  useCallback,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";

const CaptchaWidget = lazy(() => import("./captcha-widget"));

type CaptchaResult<T> = T | { error: Error };

export type Captcha = {
  /** Render this once, near the form's button. */
  captcha: ReactNode;
  /**
   * True while Cloudflare wants a click on the widget. The Android app's own sign-in screens
   * then step aside, because the widget is on this page underneath them.
   */
  needsClick: boolean;
  /** Runs a sign-in request with a fresh captcha token. Each token works once. */
  withCaptcha: <T>(
    request: (captchaToken: string | undefined) => Promise<T>,
  ) => Promise<CaptchaResult<T>>;
};

/** Off when `VITE_TURNSTILE_SITE_KEY` is not set, as in local development and E2E tests. */
export function useCaptcha(): Captcha {
  const siteKey = import.meta.env.VITE_TURNSTILE_SITE_KEY;
  const widget = useRef<TurnstileInstance>(null);
  const [needsClick, setNeedsClick] = useState(false);

  const withCaptcha = useCallback<Captcha["withCaptcha"]>(
    async (request) => {
      if (!siteKey) return request(undefined);
      const token = await widget.current
        ?.getResponsePromise()
        .catch(() => undefined);
      setNeedsClick(false);
      if (!token) {
        widget.current?.reset();
        return {
          error: new Error(
            "We couldn't check that you're not a robot. Please try again.",
          ),
        };
      }
      try {
        return await request(token);
      } finally {
        widget.current?.reset();
      }
    },
    [siteKey],
  );

  const captcha = useMemo(
    () =>
      siteKey ? (
        <Suspense fallback={null}>
          <CaptchaWidget
            ref={widget}
            siteKey={siteKey}
            onNeedsClick={setNeedsClick}
          />
        </Suspense>
      ) : null,
    [siteKey],
  );

  return { captcha, needsClick, withCaptcha };
}
