import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { importStepPhotos } from "./photo-import.ts";

type Row = Record<string, unknown>;

/** The few calls of the Supabase client that the import makes, on plain lists. */
function fakeAdmin(stored: string[], photos: Row[]) {
  const query = () => {
    const filters: [string, unknown][] = [];
    const found = () =>
      photos.filter((row) => filters.every(([key, v]) => row[key] === v));
    const chain = {
      select: () => chain,
      order: () => chain,
      limit: () => chain,
      eq: (key: string, value: unknown) => {
        filters.push([key, value]);
        return chain;
      },
      maybeSingle: async () => ({ data: found().at(-1) ?? null }),
      insert: async (row: Row) => {
        photos.push(row);
        return { error: null };
      },
      then: (done: (result: unknown) => void) =>
        done({ data: found(), count: found().length, error: null }),
    };
    return chain;
  };
  return {
    from: query,
    storage: {
      from: () => ({
        upload: async (path: string) => {
          if (stored.includes(path))
            return {
              error: {
                message: "The resource already exists",
                statusCode: "409",
              },
            };
          stored.push(path);
          return { error: null };
        },
      }),
    },
  } as unknown as Parameters<typeof importStepPhotos>[0];
}

const photo = {
  mediaId: "7",
  uuid: "u-7",
  url: "https://example.test/7.jpg",
} as Parameters<typeof importStepPhotos>[3][number];
const path = "map/pin/ps-7.jpg";

describe("importStepPhotos", () => {
  beforeEach(() => {
    vi.stubGlobal("fetch", async () => new Response("photo"));
  });
  afterEach(() => vi.unstubAllGlobals());

  it("stores a new photo", async () => {
    const stored: string[] = [];
    const rows: Row[] = [];
    const result = await importStepPhotos(
      fakeAdmin(stored, rows),
      "map",
      "pin",
      [photo],
    );
    expect(result).toEqual({ imported: 1, failed: 0 });
    expect(stored).toHaveLength(1);
  });

  it("uses the file of a photo that was removed from the pin", async () => {
    const rows: Row[] = [];
    const result = await importStepPhotos(
      fakeAdmin([path], rows),
      "map",
      "pin",
      [photo],
    );
    expect(result).toEqual({ imported: 1, failed: 0 });
    expect(rows.map((row) => row.storage_path)).toEqual([path]);
  });

  it("does not add a photo twice when another import was faster", async () => {
    const rows: Row[] = [{ pin_id: "pin", storage_path: path }];
    const result = await importStepPhotos(
      fakeAdmin([path], rows),
      "map",
      "pin",
      [photo],
    );
    expect(result).toEqual({ imported: 0, failed: 0 });
    expect(rows).toHaveLength(1);
  });
});
