import { addPinLink } from "@/lib/add-pin-link";
import { usePinLinks } from "@/lib/use-pin-links";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";

export function useAddPinLink(pinId: string | undefined, mapId: string) {
  const qc = useQueryClient();
  const linksQuery = usePinLinks(pinId);
  const links = linksQuery.data ?? [];

  return useMutation({
    mutationFn: async (rawUrl: string) => {
      if (!pinId) throw new Error("Save the pin before adding links.");
      await addPinLink({
        pinId,
        mapId,
        rawUrl,
        sortOrder: links.reduce((m, l) => Math.max(m, l.sort_order + 1), 0),
      });
    },
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ["pin-links", pinId] });
    },
    onError: (e) => {
      toast.error(e instanceof Error ? e.message : "Could not add link.");
    },
  });
}
