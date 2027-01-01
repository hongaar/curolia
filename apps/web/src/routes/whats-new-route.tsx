import { useNativeScreen } from "@/hooks/use-native-screen";
import { featureFlags } from "@/lib/feature-flags";
import { hasNativeScreens } from "@/lib/native-screen";
import { WhatsNewPage } from "@/pages/whats-new-page";

/**
 * What's new: the Android app's own screen behind the flag `nativeWhatsNew`, else the web page.
 * The screen reads its feed itself.
 */
export function WhatsNewRoute() {
  const native = featureFlags.nativeWhatsNew && hasNativeScreens();
  useNativeScreen("whatsNew", { enabled: native });
  return native ? null : <WhatsNewPage />;
}
