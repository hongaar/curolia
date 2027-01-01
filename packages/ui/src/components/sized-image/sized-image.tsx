import type * as React from "react";
import { useCallback, useEffect, useRef, useState } from "react";

import { resizedImageUrl, type ImageSize } from "../../lib/image-sizes";

/** Starts loading one screen before the image scrolls into view. */
const VIEW_MARGINS = {
  rootMargin: "100%",
  // For scrolling panels. Browsers without it start once the image is in view.
  scrollMargin: "100%",
};

export type SizedImageProps = Omit<
  React.ComponentPropsWithRef<"img">,
  "src" | "srcSet" | "sizes"
> & {
  /** Address of the image as it was uploaded. */
  src: string | undefined;
  size: ImageSize;
  /** Load it although it is not in view yet, such as the next slide. */
  preload?: boolean;
};

/**
 * An image in one of the app's fixed sizes. It shows the image as it was
 * uploaded when the app has no resizer, or when the resized one fails to load.
 */
export function SizedImage({
  src,
  size,
  preload = false,
  ref,
  onError,
  ...props
}: SizedImageProps) {
  const elementRef = useRef<HTMLImageElement | null>(null);
  const [loaded, setLoaded] = useState<{ key: string; url: string }>();
  const [failedKey, setFailedKey] = useState<string>();

  const key = `${size} ${src}`;
  const answer = !src || failedKey === key ? src : resizedImageUrl(src, size);
  const waiting = typeof answer === "function" && loaded?.key !== key;
  const shown =
    typeof answer === "function"
      ? loaded?.key === key
        ? loaded.url
        : undefined
      : answer;

  useEffect(() => {
    const element = elementRef.current;
    if (!waiting || !element || !src) return;
    let cancelled = false;

    const ask = () => {
      const current = resizedImageUrl(src, size);
      void Promise.resolve(
        typeof current === "string" ? current : current(),
      ).then(
        (url) => {
          if (!cancelled) setLoaded({ key, url });
        },
        () => {
          if (!cancelled) setFailedKey(key);
        },
      );
    };

    let observer: IntersectionObserver | undefined;
    if (preload) {
      ask();
    } else {
      observer = new IntersectionObserver((entries) => {
        if (!entries.some((entry) => entry.isIntersecting)) return;
        observer?.disconnect();
        ask();
      }, VIEW_MARGINS);
      observer.observe(element);
    }
    return () => {
      cancelled = true;
      observer?.disconnect();
    };
  }, [waiting, key, src, size, preload]);

  const setRef = useCallback(
    (element: HTMLImageElement | null) => {
      elementRef.current = element;
      if (typeof ref === "function") return ref(element);
      if (ref) ref.current = element;
    },
    [ref],
  );

  return (
    <img
      {...props}
      ref={setRef}
      src={shown}
      onError={(event) => {
        if (shown !== src) setFailedKey(key);
        else onError?.(event);
      }}
    />
  );
}
