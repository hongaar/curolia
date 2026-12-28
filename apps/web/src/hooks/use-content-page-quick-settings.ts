import { useMapMemberRole } from "@/hooks/use-map-access";
import { usePublishMapQuickSettings } from "@/lib/map-quick-settings-slot";
import { useMap } from "@/providers/map-context";
import { useCallback, useState } from "react";

/** Quick map settings state for the standalone blog and gallery pages. */
export function useContentPageQuickSettings() {
  const { activeMapId, publicView } = useMap();
  const { isOwner } = useMapMemberRole(activeMapId);
  const [open, setOpen] = useState(false);
  const available = isOwner && !publicView;
  const openSettings = useCallback(() => setOpen(true), []);
  usePublishMapQuickSettings(available ? openSettings : null);

  return { available, open, setOpen };
}
