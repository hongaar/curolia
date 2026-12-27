import { supabase } from "@/lib/supabase";
import { useAuth } from "@/providers/auth-provider";
import type { PluginDefinition } from "@curolia/plugin-contract";
import { BlogPinCardMeta } from "@curolia/ui/blog";

type PinBlogMetaSummariesProps = {
  mapId: string;
  pinId: string;
  plugins: readonly PluginDefinition[];
};

export function PinBlogMetaSummaries({
  mapId,
  pinId,
  plugins,
}: PinBlogMetaSummariesProps) {
  const { user } = useAuth();

  if (plugins.length === 0) return null;

  return (
    <BlogPinCardMeta>
      {plugins.map((plugin) => {
        const Summary = plugin.PinMetaSummary;
        if (!Summary) return null;
        return (
          <Summary
            key={plugin.id}
            supabase={supabase}
            userId={user?.id}
            pinId={pinId}
            mapId={mapId}
            pinSurface="display"
          />
        );
      })}
    </BlogPinCardMeta>
  );
}
