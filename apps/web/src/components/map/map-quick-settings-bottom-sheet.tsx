import { MapQuickSettingsSideSheet } from "@/components/map/map-quick-settings-side-sheet";
import type { MapBasemap } from "@/hooks/use-quick-settings-basemap-draft";
import type { MapRoute } from "@/lib/map-route";
import type { CuroliaMap } from "@/types/database";
import { BottomSheet } from "@curolia/ui/bottom-sheet";

/** Quick map settings on narrow screens, shared by the map, blog and gallery views. */
export function MapQuickSettingsBottomSheet({
  map,
  mapRoute,
  open,
  onOpenChange,
  onBasemapDraftChange,
}: {
  map: CuroliaMap;
  mapRoute: MapRoute;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onBasemapDraftChange?: (basemap: MapBasemap) => void;
}) {
  return (
    <BottomSheet
      open={open}
      onOpenChange={onOpenChange}
      title="Map settings"
      containBody
      snapPoints={[{ fraction: 0.85, maxPx: 640 }, { fraction: 1 }]}
      overlay="none"
      modal={false}
    >
      <MapQuickSettingsSideSheet
        key={map.id}
        map={map}
        mapRoute={mapRoute}
        onClose={() => onOpenChange(false)}
        onBasemapDraftChange={onBasemapDraftChange}
        bottomSheet
      />
    </BottomSheet>
  );
}
