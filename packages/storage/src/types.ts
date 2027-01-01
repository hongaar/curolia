/** Images anyone may see, each at a lasting address. */
export type PublicBucket = "avatars" | "map-covers" | "changelog";
/** `pin-photos` is private: only its signed addresses work, for a while. */
export type Bucket = PublicBucket | "pin-photos";

export type UploadOptions = {
  /** Put the file in place of one that is already at this path. */
  replace?: boolean;
};

/**
 * Where images are kept. The rest of the app knows only this, so another
 * provider needs a new implementation and no changes to the screens. Every
 * method throws when the provider refuses.
 */
export type ImageStorage = {
  /**
   * Addresses of pin photos by path. A path keeps its address for days, so the
   * browser can keep the photo too. A path that cannot be signed is left out.
   */
  photoUrls(paths: string[]): Promise<Record<string, string>>;
  /** As `photoUrls`, but new addresses that stop working after `seconds`. */
  temporaryPhotoUrls(
    paths: string[],
    seconds: number,
  ): Promise<Record<string, string>>;
  publicUrl(bucket: PublicBucket, path: string): string;
  upload(
    bucket: Bucket,
    path: string,
    file: Blob,
    options?: UploadOptions,
  ): Promise<void>;
  download(bucket: Bucket, path: string): Promise<Blob>;
  remove(bucket: Bucket, paths: string[]): Promise<void>;
  /** Removes every file directly in a folder. */
  removeFolder(bucket: Bucket, folder: string): Promise<void>;
};
