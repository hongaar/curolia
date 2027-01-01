import { useNativeScreen } from "@/hooks/use-native-screen";
import { featureFlags } from "@/lib/feature-flags";
import { hasNativeScreens } from "@/lib/native-screen";
import { AppSettingsPage } from "@/pages/app-settings-page";
import { useTheme } from "next-themes";

const themes = ["light", "dark", "system"];

/**
 * The settings: the Android app's own screen behind the flag `nativeSettings`, else the web
 * page. The theme stays the web app's to keep, so the native screen asks for a change here.
 */
export function SettingsRoute() {
  const native = featureFlags.nativeSettings && hasNativeScreens();
  const { setTheme } = useTheme();
  useNativeScreen("settings", {
    enabled: native,
    onAsk: async (what, data) => {
      const { theme } = data as { theme?: string };
      if (what !== "setTheme" || !theme || !themes.includes(theme)) {
        throw new Error(`Cannot do "${what}"`);
      }
      setTheme(theme);
    },
  });
  return native ? null : <AppSettingsPage />;
}
