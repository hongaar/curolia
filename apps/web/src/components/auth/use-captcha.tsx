/* eslint-disable react-refresh/only-export-components -- The hook owns the lazy widget */
import type { TurnstileInstance } from "@marsidev/react-turnstile";
import {
  lazy,
  Suspense,
  useCallback,
  useMemo,
  useRef,
  type ReactNode,
} from "react";

const CaptchaWidget = lazy(() => import("./captcha-widget"));

type CaptchaResult<T> = T | { error: Error };

export type Captcha = {
  /** Render this once, near the form's button. */
  captcha: ReactNode;
  /** Runs a sign-in request with a fresh captcha token. Each token works once. */
  withCaptcha: <T>(
    request: (captchaToken: string | undefined) => Promise<T>,
  ) => Promise<CaptchaResult<T>>;
};

/** Off when `VITE_TURNSTILE_SITE_KEY` is not set, as in local development and E2E tests. */
export function useCaptcha(): Captcha {
  const siteKey = import.meta.env.VITE_TURNSTILE_SITE_KEY;
  const widget = useRef<TurnstileInstance>(null);

  const withCaptcha = useCallback<Captcha["withCaptcha"]>(
    async (request) => {
      if (!siteKey) return request(undefined);
      const token = await widget.current
        ?.getResponsePromise()
        .catch(() => undefined);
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
          <CaptchaWidget ref={widget} siteKey={siteKey} />
        </Suspense>
      ) : null,
    [siteKey],
  );

  return { captcha, withCaptcha };
}
