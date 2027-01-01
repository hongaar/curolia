import { useIsTopScreen } from "@/hooks/use-top-pathname";
import {
  expectNativeScreen,
  openNativeScreen,
  type NativeScreenName,
  type NativeScreenParams,
} from "@/lib/native-screen";
import { useEffect, useRef } from "react";
import { useNavigate } from "react-router-dom";

/**
 * Has the Android app draw a native screen while this route is the screen on top. Pass
 * `params: null` until what the screen needs is known. A screen opened from this one covers
 * it, and the native screen then steps aside. The screen's back arrow goes one step back in
 * the history unless `onBack` says where else. `onAsk` does the work the screen leaves to the
 * web app.
 */
export function useNativeScreen(
  name: NativeScreenName,
  {
    enabled,
    params = {},
    onBack,
    onAsk,
  }: {
    enabled: boolean;
    params?: NativeScreenParams | null;
    onBack?: () => void;
    onAsk?: (what: string, data: unknown) => Promise<void>;
  },
) {
  const navigate = useNavigate();
  const onTop = useIsTopScreen();
  const key = params === null ? null : JSON.stringify(params);
  const back = useRef(onBack);
  const ask = useRef(onAsk);
  useEffect(() => {
    back.current = onBack;
    ask.current = onAsk;
  }, [onBack, onAsk]);

  useEffect(() => {
    if (!enabled || !onTop) return;
    if (key === null) return expectNativeScreen();
    return openNativeScreen(
      name,
      {
        onBack: () => (back.current ? back.current() : void navigate(-1)),
        onNavigate: (path) => void navigate(path),
        onAsk: (what, data) =>
          ask.current
            ? ask.current(what, data)
            : Promise.reject(new Error(`Nothing answers "${what}"`)),
      },
      JSON.parse(key) as NativeScreenParams,
    );
  }, [enabled, onTop, key, name, navigate]);
}
