import { ApiKeysPage } from "@/pages/api-keys-page";
import { AppSettingsPage } from "@/pages/app-settings-page";
import { InvitationsPage } from "@/pages/invitations-page";
import { MapSettingsPage } from "@/pages/map-settings-page";
import { NotificationsPage } from "@/pages/notifications-page";
import { PluginsPage } from "@/pages/plugins-page";
import { ProfilePage } from "@/pages/profile-page";
import { PublicProfilePage } from "@/pages/public-profile-page";
import { WhatsNewPage } from "@/pages/whats-new-page";
import { MapViewRoute } from "@/routes/map-view-route";
import { NativeScreenRoute } from "@/routes/native-screen-route";
import { PinDetailRoute } from "@/routes/pin-detail-route";
import { PinEditRoute } from "@/routes/pin-edit-route";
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
      <Route path="timeline" />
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
      element={<MapSettingsPage />}
    />
    <Route path="profile" element={<ProfilePage />} />
    <Route path="settings" element={<AppSettingsPage />} />
    <Route path="plugins" element={<PluginsPage />} />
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
    <Route path="whats-new" element={<WhatsNewPage />} />
    <Route path="developers/keys" element={<ApiKeysPage />} />
    <Route path=":profileSlug" element={<PublicProfilePage />} />
  </>
);
