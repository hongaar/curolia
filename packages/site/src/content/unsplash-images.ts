/** Unsplash photo credit (required when hotlinking). */
export type UnsplashCredit = {
  name: string;
  username: string;
};

export type UnsplashImage = {
  src: string;
  alt: string;
  credit: UnsplashCredit;
};

function unsplash(
  photoId: string,
  alt: string,
  credit: UnsplashCredit,
  width = 1600,
): UnsplashImage {
  return {
    src: `https://images.unsplash.com/${photoId}?w=${width}&q=80&auto=format&fit=crop`,
    alt,
    credit,
  };
}

/** Photos the app shows from Unsplash itself. The site's photos are files in `content/media/`. */
export const unsplashImages = {
  nativeHero: unsplash(
    "photo-1469474968028-56623f02e42e",
    "Sunlit mountain valley with pine forest",
    { name: "Luca Bravo", username: "lucabravo" },
    1200,
  ),
} as const;
