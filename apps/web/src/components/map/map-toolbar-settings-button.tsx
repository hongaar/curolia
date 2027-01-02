import { useBasemapTone } from "@/hooks/use-basemap-tone";
import { useMapQuickSettingsSlot } from "@/lib/map-quick-settings-slot";
import { MapPickerSettingsButton } from "@curolia/ui/map-picker";

/** The gear right of the map's name on phones. Wide screens have a button beside the view switcher. */
export function MapToolbarSettingsButton() {
  const quickSettings = useMapQuickSettingsSlot();
  const surfaceTone = useBasemapTone();
  if (!quickSettings) return null;
  return (
    <MapPickerSettingsButton
      aria-label="Map settings"
      title="Map settings"
      surfaceTone={surfaceTone}
      onClick={quickSettings.open}
    />
  );
}
