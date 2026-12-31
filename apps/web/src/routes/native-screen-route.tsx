import { useIsTopScreen } from "@/hooks/use-top-pathname";
import {
  hasNativeScreens,
  openNativeScreen,
  type NativeScreenName,
} from "@/lib/native-screen";
import { useEffect, type ReactNode } from "react";
import { useNavigate } from "react-router-dom";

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
  const navigate = useNavigate();
  const native = hasNativeScreens();
  // A screen opened from this one covers it; the native screen must not stay on top of that.
  const onTop = useIsTopScreen();

  useEffect(() => {
    if (!native || !onTop) return;
    return openNativeScreen(name, {
      onBack: () => void navigate(-1),
      onNavigate: (path) => void navigate(path),
    });
  }, [native, onTop, name, navigate]);

  return native ? null : children;
}
