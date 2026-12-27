import type { PinMapHandle } from "@/components/map/pin-map";
import { MapToolbar, MapToolbarButton } from "@curolia/ui/map-toolbar";
import { Locate, Minus, Plus, Scan } from "lucide-react";
import type { RefObject } from "react";

export function MapControlsToolbar({
  mapRef,
  onFitPins,
}: {
  mapRef: RefObject<PinMapHandle | null>;
  onFitPins: () => void;
}) {
  return (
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
      <MapToolbarButton
        icon={<Locate aria-hidden />}
        label="My location"
        onClick={() => mapRef.current?.triggerGeolocate()}
      />
    </MapToolbar>
  );
}
