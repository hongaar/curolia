import { hasNativeScreens, nativeScreenPlugin } from "@/lib/native-screen";
import { useTheme } from "next-themes";
import { useEffect } from "react";

/**
 * Tells the Android app which theme is chosen (light, dark or system), so the screens it draws
 * itself look like the web ones around them. The app keeps it for its next start.
 */
export function useNativeTheme() {
  const { theme } = useTheme();
  useEffect(() => {
    if (!theme || !hasNativeScreens()) return;
    nativeScreenPlugin.theme({ theme }).catch((error: unknown) => {
      console.error(error);
    });
  }, [theme]);
}
