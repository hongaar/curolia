import {
  isNativeScreenExpected,
  nativeScreenPlugin,
  type NativeScreenPlugin,
} from "@/lib/native-screen";
import { isLoadingSplashShown } from "@curolia/ui/loading-splash";

const LOOK_EVERY_MS = 50;

/**
 * Android's opening screen with the logo covers the web app until there is something to see,
 * so that the person sees one logo and then the first screen. A native screen takes it away
 * itself. When the first screen is a web page, this does, once nothing is loading any more.
 * Timers and not animation frames, because nothing is drawn below the opening screen.
 */
export function finishLaunchWhenReady(
  root: Element,
  plugin: Pick<NativeScreenPlugin, "ready"> = nativeScreenPlugin,
): void {
  let quiet = false;
  const look = () => {
    const busy =
      !root.hasChildNodes() ||
      isLoadingSplashShown() ||
      isNativeScreenExpected();
    // Twice in a row, because one loading screen can make place for the next.
    if (quiet && !busy) {
      plugin.ready().catch((error: unknown) => console.error(error));
      return;
    }
    quiet = !busy;
    window.setTimeout(look, LOOK_EVERY_MS);
  };
  look();
}
