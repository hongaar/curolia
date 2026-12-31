import { imageDimensionsFromFile } from "@/lib/image-dimensions";
import { supabase } from "@/lib/supabase";
import type { Photo } from "@/types/database";
import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { toast } from "sonner";

export type PinPhotoUpload = {
  id: string;
  pinId: string;
  previewUrl: string;
  /** Set once the photo is saved and part of the pin's photos. */
  photoId: string | null;
};

async function uploadPinPhoto({
  file,
  mapId,
  pinId,
  sortOrder,
}: {
  file: File;
  mapId: string;
  pinId: string;
  sortOrder: number;
}): Promise<Photo> {
  const path = `${mapId}/${pinId}/${crypto.randomUUID()}-${file.name.replace(/[^\w.-]+/g, "_")}`;
  const { error: uploadError } = await supabase.storage
    .from("pin-photos")
    .upload(path, file, { upsert: false });
  if (uploadError) throw uploadError;
  const dims = await imageDimensionsFromFile(file);
  const { data, error } = await supabase
    .from("photos")
    .insert({
      map_id: mapId,
      pin_id: pinId,
      storage_path: path,
      sort_order: sortOrder,
      ...(dims ? { width: dims.width, height: dims.height } : {}),
    })
    .select("*")
    .single();
  if (error) throw error;
  return data as Photo;
}

/**
 * Uploads photos to a pin one by one. Each is listed in `uploads` from the
 * moment it is picked, and joins the pin's photos as soon as it is saved.
 */
export function usePinPhotoUpload(
  pinId: string | undefined,
  mapId: string | null | undefined,
) {
  const qc = useQueryClient();
  const [uploads, setUploads] = useState<PinPhotoUpload[]>([]);
  const previewUrlsRef = useRef<string[]>([]);

  useEffect(
    () => () => {
      previewUrlsRef.current.forEach((url) => URL.revokeObjectURL(url));
      previewUrlsRef.current = [];
    },
    [],
  );

  async function uploadPhotos(files: File[]) {
    if (files.length === 0 || !pinId || !mapId) return;
    const photosKey = ["photos", pinId];
    const firstSortOrder =
      (qc.getQueryData<Photo[]>(photosKey)?.length ?? 0) +
      uploads.filter((u) => u.pinId === pinId && !u.photoId).length;
    const batch = files.map((file) => ({
      file,
      upload: {
        id: crypto.randomUUID(),
        pinId,
        previewUrl: URL.createObjectURL(file),
        photoId: null,
      } satisfies PinPhotoUpload,
    }));
    previewUrlsRef.current.push(...batch.map((b) => b.upload.previewUrl));
    setUploads((prev) => [...prev, ...batch.map((b) => b.upload)]);

    let failed = 0;
    for (const [index, { file, upload }] of batch.entries()) {
      try {
        const photo = await uploadPinPhoto({
          file,
          mapId,
          pinId,
          sortOrder: firstSortOrder + index,
        });
        // A refetch that started before the insert would drop the photo again.
        await qc.cancelQueries({ queryKey: photosKey });
        qc.setQueryData<Photo[]>(photosKey, (current) => [
          ...(current ?? []).filter((p) => p.id !== photo.id),
          photo,
        ]);
        setUploads((prev) =>
          prev.map((u) =>
            u.id === upload.id ? { ...u, photoId: photo.id } : u,
          ),
        );
      } catch (e) {
        console.error(e);
        failed += 1;
        setUploads((prev) => prev.filter((u) => u.id !== upload.id));
      }
    }

    if (failed > 0) {
      toast.error(
        failed === 1
          ? "Could not upload a photo. Please try again."
          : `Could not upload ${failed} photos. Please try again.`,
      );
    }
    for (const queryKey of [
      photosKey,
      ["photo-urls", pinId],
      ["map-pin-photos", mapId],
      ["photo-urls-batch", mapId],
      ["pin-side-sheet", pinId],
    ]) {
      await qc.invalidateQueries({ queryKey });
    }
  }

  return { uploads: uploads.filter((u) => u.pinId === pinId), uploadPhotos };
}
