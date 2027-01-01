import type { ImageResizing } from "@curolia/storage";

/**
 * What makes smaller copies of stored images. Off unless the build sets
 * `VITE_IMAGE_RESIZING=supabase`, which needs a paid Supabase plan with image
 * transformations turned on.
 */
export const imageResizing: ImageResizing =
  import.meta.env.VITE_IMAGE_RESIZING === "supabase" ? "supabase" : "off";
