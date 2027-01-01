import { supabase } from "@/lib/supabase";
import { imageStorage } from "@curolia/storage";

/** Every stored image of the app goes through this, not `supabase.storage`. */
export const images = imageStorage(supabase);
