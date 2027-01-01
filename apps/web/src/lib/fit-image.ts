const STORED_TYPES: Record<string, string> = {
  "image/jpeg": "jpg",
  "image/png": "png",
  "image/gif": "gif",
  "image/webp": "webp",
};

const MAX_BYTES = 2 * 1024 * 1024;
const JPEG_QUALITY = 0.85;

/** The largest width and height that still keeps the longer side within `maxSide`. */
export function fitWithin(width: number, height: number, maxSide: number) {
  const scale = Math.min(1, maxSide / Math.max(width, height));
  return {
    width: Math.max(1, Math.round(width * scale)),
    height: Math.max(1, Math.round(height * scale)),
  };
}

/**
 * Makes a picture small enough to store. A picture that is small already stays as it is; a
 * bigger one, such as a camera photo, becomes a JPEG with its longer side at most `maxSide`.
 */
export async function fitImage(
  image: Blob,
  maxSide: number,
): Promise<{ blob: Blob; ext: string }> {
  const ext = STORED_TYPES[image.type];
  if (ext && image.size <= MAX_BYTES) return { blob: image, ext };

  const smaller = await toSmallerJpeg(image, maxSide).catch(() => null);
  if (!smaller) {
    throw new Error(
      ext
        ? "Could not read this image."
        : "Please choose a JPEG, PNG, GIF, or WebP image.",
    );
  }
  return { blob: smaller, ext: "jpg" };
}

async function toSmallerJpeg(
  image: Blob,
  maxSide: number,
): Promise<Blob | null> {
  const bitmap = await createImageBitmap(image);
  try {
    const canvas = document.createElement("canvas");
    const size = fitWithin(bitmap.width, bitmap.height, maxSide);
    canvas.width = size.width;
    canvas.height = size.height;
    const ctx = canvas.getContext("2d");
    if (!ctx) return null;
    // JPEG has no transparency; without this, see-through parts turn black.
    ctx.fillStyle = "#fff";
    ctx.fillRect(0, 0, size.width, size.height);
    ctx.imageSmoothingQuality = "high";
    ctx.drawImage(bitmap, 0, 0, size.width, size.height);
    return await new Promise((resolve) =>
      canvas.toBlob(resolve, "image/jpeg", JPEG_QUALITY),
    );
  } finally {
    bitmap.close();
  }
}
