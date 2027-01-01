import { useNativeScreen } from "@/hooks/use-native-screen";
import { nativePageParams, type NativePage } from "@/lib/native-pages";
import type { NativeScreenName, NativeScreenParams } from "@/lib/native-screen";
import { useEffect, useState } from "react";
import { useLocation } from "react-router-dom";

const SCREENS: Record<string, { name: NativeScreenName; page: NativePage }> = {
  "/contact": { name: "text", page: "contact" },
  "/privacy": { name: "text", page: "privacy" },
  "/terms": { name: "text", page: "terms" },
  "/open-source": { name: "text", page: "openSource" },
  "/developers": { name: "developers", page: "developers" },
  "/licenses": { name: "licenses", page: "licenses" },
};

/** Draws the small page of the current address natively. Loaded by `SmallPages` when needed. */
export default function NativePageRoute() {
  const screen = SCREENS[useLocation().pathname.replace(/\/$/, "")];
  return screen ? <NativePageScreen key={screen.page} {...screen} /> : null;
}

/** The screen opens at once and gets what it shows a moment later. */
function NativePageScreen({
  name,
  page,
}: {
  name: NativeScreenName;
  page: NativePage;
}) {
  const [params, setParams] = useState<NativeScreenParams>({});

  useEffect(() => {
    let open = true;
    void nativePageParams(page).then((loaded) => {
      if (open) setParams(loaded);
    });
    return () => {
      open = false;
    };
  }, [page]);

  useNativeScreen(name, { enabled: true, params });
  return null;
}
