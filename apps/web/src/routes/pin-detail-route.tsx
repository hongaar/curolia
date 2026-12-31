import { featureFlags } from "@/lib/feature-flags";
import { hasNativeScreens } from "@/lib/native-screen";
import { NativePinPage } from "@/pages/native-pin-page";
import { PinDetailPage } from "@/pages/pin-detail-page";

/** A pin's page: the Android app's own screen behind the flag `nativePin`, else the web page. */
export function PinDetailRoute() {
  if (featureFlags.nativePin && hasNativeScreens()) return <NativePinPage />;
  return <PinDetailPage />;
}
