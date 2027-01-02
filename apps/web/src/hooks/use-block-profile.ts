import { parseMapViewPathname, parsePinRoutePathname } from "@/lib/map-route";
import {
  blockProfile,
  unblockProfile,
  type BlockTarget,
} from "@/lib/moderation";
import { useMap } from "@/providers/map-context";
import { useQueryClient } from "@tanstack/react-query";
import { useLocation, useNavigate } from "react-router-dom";

/**
 * Blocks and unblocks people. Either changes what the database lets this
 * person read almost everywhere, so everything on screen is read again.
 */
export function useBlockProfile() {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const { activeMap } = useMap();
  const onMap = Boolean(
    parseMapViewPathname(pathname) ?? parsePinRoutePathname(pathname),
  );

  return {
    block: async (person: BlockTarget) => {
      await blockProfile(person.id);
      // Their map can no longer be opened.
      if (onMap && activeMap?.created_by_user_id === person.id) {
        await navigate("/", { replace: true });
      }
      await qc.invalidateQueries();
    },
    unblock: async (profileId: string) => {
      await unblockProfile(profileId);
      await qc.invalidateQueries();
    },
  };
}
