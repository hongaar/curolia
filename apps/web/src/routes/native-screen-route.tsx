import { useNativeScreen } from "@/hooks/use-native-screen";
import { hasNativeScreens, type NativeScreenName } from "@/lib/native-screen";
import type { ReactNode } from "react";

/**
 * A route that the Android app draws natively. Everywhere else it shows the web page given
 * as children. See "Android app" in AGENTS.md.
 */
export function NativeScreenRoute({
  name,
  children,
}: {
  name: NativeScreenName;
  children: ReactNode;
}) {
  const native = hasNativeScreens();
  useNativeScreen(name, { enabled: native });
  return native ? null : children;
}
