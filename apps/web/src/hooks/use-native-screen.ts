import { useIsTopScreen } from "@/hooks/use-top-pathname";
import {
  openNativeScreen,
  type NativeScreenName,
  type NativeScreenParams,
} from "@/lib/native-screen";
import { useEffect } from "react";
import { useNavigate } from "react-router-dom";

/**
 * Has the Android app draw a native screen while this route is the screen on top. Pass
 * `params: null` until what the screen needs is known. A screen opened from this one covers
 * it, and the native screen then steps aside.
 */
export function useNativeScreen(
  name: NativeScreenName,
  {
    enabled,
    params = {},
  }: { enabled: boolean; params?: NativeScreenParams | null },
) {
  const navigate = useNavigate();
  const onTop = useIsTopScreen();
  const key = params === null ? null : JSON.stringify(params);

  useEffect(() => {
    if (!enabled || !onTop || key === null) return;
    return openNativeScreen(
      name,
      {
        onBack: () => void navigate(-1),
        onNavigate: (path) => void navigate(path),
      },
      JSON.parse(key) as NativeScreenParams,
    );
  }, [enabled, onTop, key, name, navigate]);
}
