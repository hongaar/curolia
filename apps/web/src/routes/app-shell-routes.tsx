import { featureFlags } from "@/lib/feature-flags";
import { ApiKeysPage } from "@/pages/api-keys-page";
import { InvitationsPage } from "@/pages/invitations-page";
import { NotificationsPage } from "@/pages/notifications-page";
import { PublicProfilePage } from "@/pages/public-profile-page";
import { MapViewRoute } from "@/routes/map-view-route";
import { NativeScreenRoute } from "@/routes/native-screen-route";
import { PinDetailRoute } from "@/routes/pin-detail-route";
import { PinEditRoute } from "@/routes/pin-edit-route";
import { MapSettingsRoute } from "@/routes/map-settings-route";
import { PluginsRoute } from "@/routes/plugins-route";
import { SettingsRoute } from "@/routes/settings-route";
import { WhatsNewRoute } from "@/routes/whats-new-route";
import { ProfileRoute } from "@/routes/profile-route";
import { PublicMapShortcutRedirect } from "@/routes/public-map-shortcut-redirect";
import { Navigate, Route } from "react-router-dom";

/** Child routes rendered inside AppShell (shared by App and the mobile stack layout). */
export const appShellRouteElements = (
  <>
    <Route
      path=":profileSlug/:mapSlug"
      element={<PublicMapShortcutRedirect />}
    />
    <Route path=":profileSlug/:mapSlug" element={<MapViewRoute />}>
      <Route path="map" />
      <Route path="blog" />
      <Route path="gallery" />
    </Route>
    <Route
      path=":profileSlug/:mapSlug/pin/:pinSlug/edit"
      element={<PinEditRoute />}
    />
    <Route
      path=":profileSlug/:mapSlug/pin/:pinSlug"
      element={<PinDetailRoute />}
    />
    <Route
      path=":profileSlug/:mapSlug/settings"
      element={<MapSettingsRoute />}
    />
    <Route path="profile" element={<ProfileRoute />} />
    <Route path="settings" element={<SettingsRoute />} />
    <Route path="plugins" element={<PluginsRoute />} />
    <Route
      path="settings/plugins"
      element={<Navigate to="/plugins" replace />}
    />
    <Route
      path="settings/connectors"
      element={<Navigate to="/plugins" replace />}
    />
    <Route
      path="notifications"
      element={
        <NativeScreenRoute name="notifications">
          <NotificationsPage />
        </NativeScreenRoute>
      }
    />
    <Route path="invitations" element={<InvitationsPage />} />
    <Route path="whats-new" element={<WhatsNewRoute />} />
    <Route
      path="developers/keys"
      element={
        <NativeScreenRoute
          name="apiKeys"
          enabled={featureFlags.nativeSmallPages}
        >
          <ApiKeysPage />
        </NativeScreenRoute>
      }
    />
    <Route path=":profileSlug" element={<PublicProfilePage />} />
  </>
);
