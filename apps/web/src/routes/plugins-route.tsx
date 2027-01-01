import { useNativeScreen } from "@/hooks/use-native-screen";
import { featureFlags } from "@/lib/feature-flags";
import { hasNativeScreens } from "@/lib/native-screen";
import { fetchUserPlugins, setPluginEnabled } from "@/lib/user-plugins";
import { PluginsPage } from "@/pages/plugins-page";
import { pluginList } from "@/plugins/registry";
import { useAuth } from "@/providers/auth-provider";
import { useQuery, useQueryClient } from "@tanstack/react-query";

/**
 * The plugins: the Android app's own list behind the flag `nativePlugins`, else the web page.
 * The web app knows the plugins and turns one on or off for the screen, which
 * links accounts and saves a plugin's own options by itself and then says so (`pluginChanged`).
 */
export function PluginsRoute() {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const native = featureFlags.nativePlugins && hasNativeScreens();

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
              })),
          ),
        }
      : null,
    onAsk: async (what, data) => {
      const { id, enabled } = data as { id?: string; enabled?: boolean };
      if (!user) throw new Error("Signed out");
      const readAgain = async () => {
        await queryClient.invalidateQueries({
          queryKey: ["user_plugins", user.id],
        });
        await queryClient.invalidateQueries({
          queryKey: ["plugin_oauth_link_status"],
          exact: false,
        });
      };
      if (what === "pluginChanged") return readAgain();
      if (what !== "setPluginEnabled" || !id || typeof enabled !== "boolean") {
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
      await readAgain();
    },
  });

  return native ? null : <PluginsPage />;
}
