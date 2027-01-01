import { useNativeScreen } from "@/hooks/use-native-screen";
import { featureFlags } from "@/lib/feature-flags";
import { hasNativeScreens } from "@/lib/native-screen";
import { fetchUserPlugins, setPluginEnabled } from "@/lib/user-plugins";
import { PluginsPage } from "@/pages/plugins-page";
import { pluginList } from "@/plugins/registry";
import { useAuth } from "@/providers/auth-provider";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useSearchParams } from "react-router-dom";

/** Added to the address to get the web's page, which links accounts and has each plugin's options. */
const FULL_PLUGINS = "form=full";

/**
 * The plugins: the Android app's own list behind the flag `nativePlugins`, else the web page.
 * The web app knows the plugins and turns one on or off for the screen. Linking an account and
 * a plugin's own options stay on the web's page, which also takes the way back from linking.
 */
export function PluginsRoute() {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [search] = useSearchParams();
  const native =
    featureFlags.nativePlugins &&
    hasNativeScreens() &&
    search.get("form") !== "full" &&
    !search.has("plugin_oauth");

  const userPlugins = useQuery({
    queryKey: ["user_plugins", user?.id],
    queryFn: () => (user ? fetchUserPlugins(user.id) : []),
    enabled: Boolean(native && user),
  });
  const chosen = userPlugins.data;

  useNativeScreen("plugins", {
    enabled: native,
    params: chosen
      ? {
          full: `/plugins?${FULL_PLUGINS}`,
          plugins: JSON.stringify(
            pluginList
              .filter((plugin) => plugin.implemented)
              .map((plugin) => ({
                id: plugin.id,
                name: plugin.displayName,
                description: plugin.description ?? "Plugin integration.",
                experimental: Boolean(plugin.experimental),
                enabled:
                  chosen.find((c) => c.plugin_type_id === plugin.id)?.enabled ??
                  false,
                setup: Boolean(
                  plugin.contributions?.oauth?.length ||
                  plugin.AccountSettingsPanel,
                ),
              })),
          ),
        }
      : null,
    onAsk: async (what, data) => {
      const { id, enabled } = data as { id?: string; enabled?: boolean };
      if (
        what !== "setPluginEnabled" ||
        !user ||
        !id ||
        typeof enabled !== "boolean"
      ) {
        throw new Error(`Cannot do "${what}"`);
      }
      try {
        await setPluginEnabled(
          user.id,
          chosen?.find((c) => c.plugin_type_id === id),
          id,
          enabled,
        );
      } catch {
        throw new Error("Could not change the plugin. Try again.");
      }
      await queryClient.invalidateQueries({
        queryKey: ["user_plugins", user.id],
      });
      await queryClient.invalidateQueries({
        queryKey: ["plugin_oauth_link_status"],
        exact: false,
      });
    },
  });

  return native ? null : <PluginsPage />;
}
