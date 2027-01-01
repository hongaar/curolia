/**
 * The sizes a screen may ask an image in, by the longest side: `small` 320 px,
 * `medium` 960 px, `large` 2048 px, or `original` as it was uploaded.
 */
export type ImageSize = "small" | "medium" | "large" | "original";

/**
 * Gives the address of an image in a size. Answers with a function when it has
 * to ask for the address, so that only images that are shown are asked for.
 */
export type ImageResizer = (
  url: string,
  size: ImageSize,
) => string | (() => Promise<string>);

let resizer: ImageResizer | null = null;

/** Set once, when the app starts. Without one, images are shown as uploaded. */
export function setImageResizer(next: ImageResizer | null) {
  resizer = next;
}

export function resizedImageUrl(
  url: string,
  size: ImageSize,
): ReturnType<ImageResizer> {
  return resizer && size !== "original" ? resizer(url, size) : url;
}

/** The smallest size that looks sharp at a width in CSS pixels. */
export function imageSizeForWidth(width: number): ImageSize {
  if (width <= 160) return "small";
  return width <= 640 ? "medium" : "large";
}

/**
 * For images that are not an `<img>`, such as the background of a marker:
 * calls back with the resized address once it has loaded, or with the address
 * as it was when it could not. Not needed when `resizedImageUrl` answers with
 * the same address.
 */
export function loadResizedImage(
  url: string,
  size: ImageSize,
  onReady: (url: string) => void,
): () => void {
  let cancelled = false;
  const ready = (shown: string) => {
    if (!cancelled) onReady(shown);
  };
  const answer = resizedImageUrl(url, size);
  void Promise.resolve(typeof answer === "string" ? answer : answer()).then(
    (resized) => {
      if (cancelled) return;
      if (resized === url) return ready(url);
      const image = new Image();
      image.onload = () => ready(resized);
      image.onerror = () => ready(url);
      image.src = resized;
    },
    () => ready(url),
  );
  return () => {
    cancelled = true;
  };
}
