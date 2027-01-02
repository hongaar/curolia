/** What deleting an account needs from the database and the storage provider. */
export type DeleteAccountDeps = {
  /** The stored files that go with the account, read before the account is gone. */
  files(): Promise<{ bucket_id: string; path: string }[]>;
  /** Deletes the account and all its rows at once, or throws. */
  deleteAccount(): Promise<void>;
  remove(bucket: string, paths: string[]): Promise<void>;
};

/** Storage takes a limited number of files for each request. */
const BATCH = 100;

/** Whether what the person typed to confirm is their own email address. */
export function confirms(typed: unknown, email: string | undefined): boolean {
  return (
    typeof typed === "string" &&
    !!email &&
    typed.trim().toLowerCase() === email.trim().toLowerCase()
  );
}

/**
 * Deletes an account, then its stored files, and answers how many files could not be deleted.
 * The rows go first: a file without its row shows nowhere and the daily cleanup finds it, while
 * a row without its file would be a broken photo if deleting the account then failed.
 */
export async function deleteAccount(deps: DeleteAccountDeps): Promise<number> {
  const files = await deps.files();
  await deps.deleteAccount();

  let left = 0;
  for (const bucket of new Set(files.map((file) => file.bucket_id))) {
    const paths = files
      .filter((file) => file.bucket_id === bucket)
      .map((file) => file.path);
    for (let start = 0; start < paths.length; start += BATCH) {
      const batch = paths.slice(start, start + BATCH);
      try {
        await deps.remove(bucket, batch);
      } catch (error) {
        console.error(`delete-account: files left in ${bucket}`, error);
        left += batch.length;
      }
    }
  }
  return left;
}
