import { useEffect, useState } from "react";

type PinDetailParts = typeof import("./pin-detail-parts");

let loadedParts: PinDetailParts | null = null;
let partsPromise: Promise<PinDetailParts> | null = null;

/** Loaded once. A failed load is tried again. */
function loadPinDetailParts(): Promise<PinDetailParts> {
  partsPromise ??= import("./pin-detail-parts").then(
    (parts) => {
      loadedParts = parts;
      return parts;
    },
    (error: unknown) => {
      partsPromise = null;
      throw error;
    },
  );
  return partsPromise;
}

/** Have the parts there before a pin is opened. Opening one reports a failure. */
export function preloadPinDetailParts(): void {
  loadPinDetailParts().catch(() => undefined);
}

/**
 * The parts of the pin details, or null while they load. Call it as soon as a
 * pin is opened, so that they load together with the pin's own data.
 *
 * This does not use Suspense: React keeps back what replaces a fallback until
 * 300 ms after the fallback, so the first pin opened that much later.
 */
export function usePinDetailParts(): PinDetailParts | null {
  const [parts, setParts] = useState(loadedParts);
  const [failure, setFailure] = useState<{ error: unknown } | null>(null);

  useEffect(() => {
    if (parts) return;
    let current = true;
    loadPinDetailParts().then(
      (loaded) => {
        if (current) setParts(loaded);
      },
      (error: unknown) => {
        if (current) setFailure({ error });
      },
    );
    return () => {
      current = false;
    };
  }, [parts]);

  // To the page's error boundary.
  if (failure) throw failure.error;
  return parts;
}
