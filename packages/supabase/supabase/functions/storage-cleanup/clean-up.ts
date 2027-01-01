/** What the cleanup needs from the database and the storage provider. */
export type CleanUpDeps = {
  nextFiles(): Promise<{ bucket_id: string; path: string }[]>;
  remove(bucket: string, paths: string[]): Promise<void>;
  /** Notes which of these files are gone, and answers how many. */
  recordDeleted(bucket: string, paths: string[]): Promise<number>;
};

/**
 * Deletes the files the database offers, a batch at a time, until it offers
 * none. The database decides which files may go; this only carries it out.
 */
export async function cleanUp(deps: CleanUpDeps): Promise<number> {
  let deleted = 0;
  for (;;) {
    const files = await deps.nextFiles();
    if (files.length === 0) return deleted;

    for (const bucket of new Set(files.map((file) => file.bucket_id))) {
      const paths = files
        .filter((file) => file.bucket_id === bucket)
        .map((file) => file.path);
      await deps.remove(bucket, paths);
      const gone = await deps.recordDeleted(bucket, paths);
      deleted += gone;
      // Storage can skip a file without an error. Going on would offer it again forever.
      if (gone < paths.length) {
        throw new Error(
          `${paths.length - gone} files in ${bucket} were not deleted`,
        );
      }
    }
  }
}
