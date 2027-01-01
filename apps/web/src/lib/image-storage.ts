import { imageResizing } from "@/lib/image-resizing";
import { supabase } from "@/lib/supabase";
import { imageStorage } from "@curolia/storage";
import { setImageResizer } from "@curolia/ui/lib/image-sizes";

/** Every stored image of the app goes through this, not `supabase.storage`. */
export const images = imageStorage(supabase, imageResizing);

setImageResizer(images.resizedUrl);
