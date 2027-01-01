import { describe, expect, it } from "vitest";
import { cleanUp } from "./clean-up.ts";

type File = { bucket_id: string; path: string };

/** `stuck` files stay in the storage, without an error. */
function setUp(files: File[], stuck: string[] = []) {
  let left = files;
  const removed: string[] = [];
  return {
    removed,
    deps: {
      nextFiles: async () => left.slice(0, 2),
      remove: async (bucket: string, paths: string[]) => {
        removed.push(...paths.map((path) => `${bucket}/${path}`));
      },
      recordDeleted: async (bucket: string, paths: string[]) => {
        const gone = paths.filter((path) => !stuck.includes(path));
        left = left.filter(
          (file) => file.bucket_id !== bucket || !gone.includes(file.path),
        );
        return gone.length;
      },
    },
  };
}

describe("cleanUp", () => {
  it("deletes batch after batch, each file from its own bucket", async () => {
    const { deps, removed } = setUp([
      { bucket_id: "avatars", path: "a" },
      { bucket_id: "pin-photos", path: "b" },
      { bucket_id: "pin-photos", path: "c" },
    ]);
    expect(await cleanUp(deps)).toBe(3);
    expect(removed).toEqual(["avatars/a", "pin-photos/b", "pin-photos/c"]);
  });

  it("does nothing when the database offers no files", async () => {
    const { deps, removed } = setUp([]);
    expect(await cleanUp(deps)).toBe(0);
    expect(removed).toEqual([]);
  });

  it("stops when a file is still there after deleting it", async () => {
    const { deps } = setUp([{ bucket_id: "pin-photos", path: "a" }], ["a"]);
    await expect(cleanUp(deps)).rejects.toThrow("1 files in pin-photos");
  });
});
