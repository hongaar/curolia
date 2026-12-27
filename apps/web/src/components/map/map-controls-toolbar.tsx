import type { PinMapHandle } from "@/components/map/pin-map";
import {
  initialLocateButtonKind,
  loadLocateButtonKind,
  LOCATE_MAX_AGE_MS,
  LOCATE_TIMEOUT_MS,
  locationButtonErrorMessage,
} from "@/lib/native-geolocation";
import {
  MapSystemLocationButton,
  MapToolbar,
  MapToolbarButton,
} from "@curolia/ui/map-toolbar";
import { Locate, Minus, Plus, Scan } from "lucide-react";
import { useEffect, useState, type RefObject } from "react";
import { toast } from "sonner";

function showLocateError(message: string) {
  // One tap can report both a refusal and an error, so replace the first.
  toast.error(message, { id: "locate-error" });
}

export function MapControlsToolbar({
  mapRef,
  onFitPins,
}: {
  mapRef: RefObject<PinMapHandle | null>;
  onFitPins: () => void;
}) {
  const [locateButton, setLocateButton] = useState(initialLocateButtonKind);

  useEffect(() => {
    if (locateButton) return;
    let cancelled = false;
    void loadLocateButtonKind().then((kind) => {
      if (!cancelled) setLocateButton(kind);
    });
    return () => {
      cancelled = true;
    };
  }, [locateButton]);

  return (
    <>
      <MapToolbar>
        <MapToolbarButton
          icon={<Scan aria-hidden />}
          label="Fit pins"
          title="Fit map to visible pins"
          onClick={onFitPins}
        />
        <MapToolbarButton
          icon={<Plus aria-hidden />}
          label="Zoom in"
          hideOnMobile
          onClick={() => mapRef.current?.zoomIn()}
        />
        <MapToolbarButton
          icon={<Minus aria-hidden />}
          label="Zoom out"
          hideOnMobile
          onClick={() => mapRef.current?.zoomOut()}
        />
        {locateButton === "own" ? (
          <MapToolbarButton
            icon={<Locate aria-hidden />}
            label="My location"
            onClick={() => mapRef.current?.triggerGeolocate()}
          />
        ) : null}
      </MapToolbar>
      {locateButton === "system" ? (
        <MapSystemLocationButton
          maximumAgeMs={LOCATE_MAX_AGE_MS}
          timeoutMs={LOCATE_TIMEOUT_MS}
          onDenied={() => showLocateError("Location permission denied.")}
          onPosition={(position) =>
            mapRef.current?.showUserPosition(position as GeolocationPosition)
          }
          onError={(code) => showLocateError(locationButtonErrorMessage(code))}
        />
      ) : null}
    </>
  );
}
