import { useNativeScreen } from "@/hooks/use-native-screen";
import { featureFlags } from "@/lib/feature-flags";
import type { NativePage } from "@/lib/native-pages";
import {
  hasNativeScreens,
  type NativeScreenName,
  type NativeScreenParams,
} from "@/lib/native-screen";
import { useEffect, useState, type ReactNode } from "react";

/**
 * One of the small pages (texts, licenses, API docs, API keys), which the Android app draws
 * natively behind the flag `nativeSmallPages`. Everywhere else it shows the web page given as
 * children. `page` names what the screen shows; it comes with the app but is loaded apart, so
 * that the web does not download it. The screen opens at once and gets it a moment later.
 */
export function NativePageRoute({
  name,
  page,
  children,
}: {
  name: NativeScreenName;
  page?: NativePage;
  children: ReactNode;
}) {
  const native = featureFlags.nativeSmallPages && hasNativeScreens();
  const [params, setParams] = useState<NativeScreenParams>({});

  useEffect(() => {
    if (!native || !page) return;
    let open = true;
    void import("@/lib/native-pages")
      .then((pages) => pages.nativePageParams(page))
      .then((loaded) => {
        if (open) setParams(loaded);
      });
    return () => {
      open = false;
    };
  }, [native, page]);

  useNativeScreen(name, { enabled: native, params });
  return native ? null : children;
}
