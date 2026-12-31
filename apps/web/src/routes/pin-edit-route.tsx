import { featureFlags } from "@/lib/feature-flags";
import { hasNativeScreens } from "@/lib/native-screen";
import { FULL_PIN_FORM, NativePinEditPage } from "@/pages/native-pin-edit-page";
import { PinEditPage } from "@/pages/pin-edit-page";
import { useLocation } from "react-router-dom";

/**
 * The screen that changes a pin: the Android app's own behind the flag `nativePinEdit`, else
 * the web's form. The native screen links to the web's form for what it cannot change yet.
 */
export function PinEditRoute() {
  const { search } = useLocation();
  const full = search.slice(1).split("&").includes(FULL_PIN_FORM);
  if (featureFlags.nativePinEdit && hasNativeScreens() && !full) {
    return <NativePinEditPage />;
  }
  return <PinEditPage />;
}
