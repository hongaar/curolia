import { useMapSlugRouteSync } from "@/hooks/use-map-slug-route-sync";
import { useMapViewAccess } from "@/hooks/use-map-view-access";
import { useNativeScreen } from "@/hooks/use-native-screen";
import {
  useMapMemberRole,
  useUnreadNotificationsCount,
} from "@/hooks/use-map-access";
import { useNativeAccount } from "@/hooks/use-native-account";
import { useOpenOwnProfile } from "@/hooks/use-own-profile";
import { pinEditHref } from "@/lib/app-paths";
import { createPinAtLocation } from "@/lib/create-pin-at-location";
import { featureFlags } from "@/lib/feature-flags";
import { invalidateHomeFeed } from "@/lib/home-feed";
import { mapRouteForMap } from "@/lib/map-route";
import { nativeMapChoices, nativeMapViews } from "@/lib/native-map-params";
import { useAuth } from "@/providers/auth-provider";
import { useMap } from "@/providers/map-context";
import { useQueryClient } from "@tanstack/react-query";
import { useNavigate, useParams } from "react-router-dom";

/**
 * The map as the Android app draws it itself (feature flag `nativeMap`). The web app still
 * works out which map the address means and whether it may be seen, and tells the app.
 */
export function NativeMapPage() {
  const { profileSlug, mapSlug } = useParams<{
    profileSlug: string;
    mapSlug: string;
  }>();
  useMapSlugRouteSync(profileSlug, mapSlug);
  useMapViewAccess();
  const { activeMap, memberMaps } = useMap();
  const { user, signOut } = useAuth();
  const account = useNativeAccount();
  const openProfile = useOpenOwnProfile();
  const unread = useUnreadNotificationsCount(user?.id).data ?? 0;
  // The maps to switch to. Someone else's map is not among them, so the list then leads home.
  const maps = nativeMapChoices(memberMaps);
  const route = activeMap ? mapRouteForMap(activeMap) : null;

  const { canEdit } = useMapMemberRole(activeMap?.id);
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  useNativeScreen("map", {
    enabled: true,
    // A new pin is made here, where its place is named, and then opened to be filled in.
    onAsk: async (what, data) => {
      if (what === "signOut") {
        await signOut();
        // This address needs an account, so leave it for the welcome.
        void navigate("/", { replace: true });
        return;
      }
      if (what === "openProfile") {
        await openProfile();
        return;
      }
      if (what !== "addPin" || !activeMap || !route || !canEdit) {
        throw new Error(`Cannot do "${what}"`);
      }
      const { lat, lng, zoom } = data as {
        lat: number;
        lng: number;
        zoom: number;
      };
      const pin = await createPinAtLocation({
        mapId: activeMap.id,
        lat,
        lng,
        zoom,
      });
      await queryClient.invalidateQueries({ queryKey: ["pins", activeMap.id] });
      invalidateHomeFeed(queryClient);
      void navigate(pinEditHref(route, pin.slug));
    },
    params:
      activeMap && route
        ? {
            id: activeMap.id,
            name: activeMap.name,
            emoji: activeMap.icon_emoji,
            style: activeMap.style,
            path: `/${route.profileSlug}/${route.mapSlug}`,
            views: nativeMapViews(activeMap),
            maps,
            canAdd: canEdit ? "1" : null,
            signedIn: user ? "1" : null,
            person: account.name,
            avatar: account.avatar,
            unread: unread > 0 ? String(unread) : null,
            timeline: featureFlags.timelineView ? "1" : null,
          }
        : null,
  });

  return null;
}
