import type { SupabaseClient } from "@supabase/supabase-js";

/**
 * Copies one person's own maps from one Supabase project to another, with pins, tags, links,
 * photos, covers and plugin data. Ids stay the same, so a next run replaces the earlier copy.
 *
 * Left out: sign-ins with other services, calendar feed addresses, and everything about other
 * people (members, invitations, comments, reactions).
 */

type Row = Record<string, unknown>;

const PAGE = 1000;
const BATCH = 200;
/** Map plugin settings that give access to the map from outside. */
const SECRET_PLUGIN_SETTINGS = ["feedToken", "publishFeed"];

export type CopySummary = {
  maps: number;
  pins: number;
  photos: number;
  filesCopied: number;
  filesKept: number;
  filesRemoved: number;
};

/** A `fetch` that refuses everything that could change the project it talks to. */
export function readOnlyFetch(inner: typeof fetch = fetch): typeof fetch {
  return (input, init) => {
    const method = (
      init?.method ?? (input instanceof Request ? input.method : "GET")
    ).toUpperCase();
    if (method !== "GET" && method !== "HEAD") {
      throw new Error(`Refused a ${method} request to the source project.`);
    }
    return inner(input, init);
  };
}

/** Rows from `select *`, without the columns that must not go along. */
export function without(rows: Row[], ...columns: string[]): Row[] {
  return rows.map((row) =>
    Object.fromEntries(
      Object.entries(row).filter(([column]) => !columns.includes(column)),
    ),
  );
}

export function withoutSecrets(mapPlugin: Row): Row {
  const [config] = without(
    [(mapPlugin.config ?? {}) as Row],
    ...SECRET_PLUGIN_SETTINGS,
  );
  return { ...mapPlugin, config };
}

/** The file of a public cover address and that address in the other project. */
export function movedCover(
  coverUrl: string,
  fromUrl: string,
  toUrl: string,
): { path: string; url: string } | null {
  const prefix = "/storage/v1/object/public/map-covers/";
  const url = URL.canParse(coverUrl) ? new URL(coverUrl) : null;
  if (url?.origin !== new URL(fromUrl).origin) return null;
  if (!url.pathname.startsWith(prefix)) return null;
  return {
    path: decodeURIComponent(url.pathname.slice(prefix.length)),
    url: new URL(url.pathname + url.search, toUrl).href,
  };
}

/** Only what went wrong: details can quote someone's data, and the workflow's log is public. */
function check(step: string, error: { message: string } | null): void {
  if (error) throw new Error(`${step}: ${error.message}`);
}

type Project = { url: string; client: SupabaseClient };

async function readAll(
  { client }: Project,
  table: string,
  order: string[],
  filter: [column: string, value: string],
  columns = "*",
): Promise<Row[]> {
  const rows: Row[] = [];
  for (;;) {
    let query = client
      .from(table)
      .select(columns)
      .eq(...filter);
    for (const column of order) query = query.order(column);
    const { data, error } = await query.range(
      rows.length,
      rows.length + PAGE - 1,
    );
    check(`Read ${table}`, error);
    const page = (data ?? []) as unknown as Row[];
    rows.push(...page);
    if (page.length < PAGE) return rows;
  }
}

function batches<T>(items: T[], size = BATCH): T[][] {
  return Array.from({ length: Math.ceil(items.length / size) }, (_, i) =>
    items.slice(i * size, (i + 1) * size),
  );
}

async function insert({ client }: Project, table: string, rows: Row[]) {
  for (const batch of batches(rows)) {
    const { error } = await client.from(table).insert(batch);
    check(`Write ${table}`, error);
  }
}

/** Runs something again when it fails: among hundreds of files, one now and then does. */
export async function withRetries<T>(
  run: () => Promise<T>,
  waits = [1000, 4000, 10_000],
): Promise<T> {
  for (const wait of waits) {
    try {
      return await run();
    } catch {
      await new Promise((resolve) => setTimeout(resolve, wait));
    }
  }
  return run();
}

async function copyFile(
  from: Project,
  to: Project,
  bucket: string,
  path: string,
): Promise<void> {
  const { data, error } = await from.client.storage.from(bucket).download(path);
  check(`Download a file from ${bucket}`, error);
  const { error: uploadError } = await to.client.storage
    .from(bucket)
    .upload(path, await data!.arrayBuffer(), {
      contentType: data!.type,
      upsert: true,
    });
  check(`Upload a file to ${bucket}`, uploadError);
}

/** The people in both projects: the named one in `to`, and whoever has the same email in `from`. */
async function findOwners(from: Project, to: Project, profileSlug: string) {
  const { data: target, error } = await to.client
    .from("profiles")
    .select("id, gravatar_hash")
    .eq("slug", profileSlug)
    .maybeSingle();
  check("Find the profile", error);
  if (!target) throw new Error("There is no profile with that name.");
  if (!target.gravatar_hash) throw new Error("That profile has no email.");

  // A hash of the email address, so this never handles the address itself.
  const { data: sources, error: sourceError } = await from.client
    .from("profiles")
    .select("id")
    .eq("gravatar_hash", target.gravatar_hash);
  check("Find the same person", sourceError);
  if (sources?.length !== 1) {
    throw new Error("No account with the same email address to copy from.");
  }
  return {
    fromOwner: sources[0]!.id as string,
    toOwner: target.id as string,
  };
}

async function copyMap(
  from: Project,
  to: Project,
  map: Row,
  fromOwner: string,
  toOwner: string,
  summary: CopySummary,
): Promise<void> {
  const mapId = map.id as string;
  const ofMap: [string, string] = ["map_id", mapId];

  // Read everything first, so a failure here leaves the earlier copy as it was.
  const [tags, pins, photos, links, metadata, plugins, entityData, pinTags] =
    await Promise.all([
      readAll(from, "tags", ["id"], ofMap),
      readAll(from, "pins", ["id"], ofMap),
      readAll(from, "photos", ["id"], ofMap),
      readAll(from, "pin_links", ["id"], ofMap),
      readAll(from, "pin_metadata", ["id"], ofMap),
      readAll(from, "map_plugins", ["id"], ofMap),
      readAll(from, "plugin_entity_data", ["id"], ofMap),
      readAll(
        from,
        "pin_tags",
        ["pin_id", "tag_id"],
        ["pins.map_id", mapId],
        "*, pins!inner(map_id)",
      ),
    ]);
  const earlierPhotos = await readAll(to, "photos", ["id"], ofMap);

  const cover =
    typeof map.cover_url === "string"
      ? movedCover(map.cover_url, from.url, to.url)
      : null;
  const mapRow = {
    ...map,
    created_by_user_id: toOwner,
    cover_photo_id: null,
    cover_url: cover ? cover.url : map.cover_url,
  };
  check("Write maps", (await to.client.from("maps").upsert(mapRow)).error);
  check(
    "Write map_members",
    (
      await to.client
        .from("map_members")
        .upsert({ map_id: mapId, user_id: toOwner, role: "owner" })
    ).error,
  );

  // Photos, links, tags of pins and plugin data go with the pins.
  for (const table of ["pins", "tags", "map_plugins"]) {
    const { error } = await to.client
      .from(table)
      .delete()
      .eq(...ofMap);
    check(`Clear ${table}`, error);
  }

  await insert(to, "tags", tags);
  await insert(
    to,
    "pins",
    without(pins, "place_id", "created_by_user_id", "modified_by_user_id"),
  );
  // The database fills in the maker of a new pin itself, and sees nobody signed in here.
  const ownPins = pins.filter((pin) => pin.created_by_user_id === fromOwner);
  for (const batch of batches(ownPins, 100)) {
    const { error } = await to.client
      .from("pins")
      .update({ created_by_user_id: toOwner })
      .in(
        "id",
        batch.map((pin) => pin.id),
      );
    check("Write pins", error);
  }
  await insert(to, "pin_tags", without(pinTags, "pins"));
  await insert(to, "photos", photos);
  await insert(to, "pin_links", links);
  await insert(to, "pin_metadata", metadata);
  await insert(
    to,
    "plugin_entity_data",
    entityData.filter((row) => row.entity_type === "pin"),
  );
  // After the pins: a new pin starts background work for the plugins its map has.
  await insert(to, "map_plugins", plugins.map(withoutSecrets));

  const paths = new Set(
    photos.flatMap((photo) =>
      photo.storage_path ? [photo.storage_path as string] : [],
    ),
  );
  const files = to.client.storage.from("pin-photos");
  for (const batch of batches([...paths], 8)) {
    await Promise.all(
      batch.map(async (path) => {
        // A stored photo never changes: a new one gets a new name.
        if ((await files.exists(path)).data) {
          summary.filesKept += 1;
          return;
        }
        await withRetries(() => copyFile(from, to, "pin-photos", path));
        summary.filesCopied += 1;
      }),
    );
  }
  const gone = earlierPhotos.flatMap((photo) =>
    photo.storage_path && !paths.has(photo.storage_path as string)
      ? [photo.storage_path as string]
      : [],
  );
  for (const batch of batches(gone, 100)) {
    check("Remove old photos", (await files.remove(batch)).error);
    summary.filesRemoved += batch.length;
  }
  if (cover)
    await withRetries(() => copyFile(from, to, "map-covers", cover.path));

  // Writing pins counts as changing the map, so its own date goes back last.
  const { error } = await to.client
    .from("maps")
    .update({ cover_photo_id: map.cover_photo_id, updated_at: map.updated_at })
    .eq("id", mapId);
  check("Write maps", error);

  summary.maps += 1;
  summary.pins += pins.length;
  summary.photos += photos.length;
}

export async function copyMaps(
  from: Project,
  to: Project,
  profileSlug: string,
): Promise<CopySummary> {
  if (new URL(from.url).origin === new URL(to.url).origin) {
    throw new Error("Both projects are the same one.");
  }
  const { fromOwner, toOwner } = await findOwners(from, to, profileSlug);
  const maps = await readAll(
    from,
    "maps",
    ["id"],
    ["created_by_user_id", fromOwner],
  );

  for (const batch of batches(maps, 100)) {
    const { data, error } = await to.client
      .from("maps")
      .select("id")
      .in(
        "id",
        batch.map((map) => map.id),
      )
      .neq("created_by_user_id", toOwner);
    check("Look for earlier copies", error);
    if (data?.length) {
      throw new Error("A map to copy belongs to someone else there already.");
    }
  }

  // Which plugins are on, without their settings: those hold sign-ins with other services.
  const userPlugins = await readAll(
    from,
    "user_plugins",
    ["id"],
    ["user_id", fromOwner],
  );
  const { error } = await to.client.from("user_plugins").upsert(
    userPlugins
      .filter((plugin) => plugin.enabled)
      .map((plugin) => ({
        user_id: toOwner,
        plugin_type_id: plugin.plugin_type_id,
        enabled: true,
      })),
    { onConflict: "user_id,plugin_type_id", ignoreDuplicates: true },
  );
  check("Write user_plugins", error);

  const summary: CopySummary = {
    maps: 0,
    pins: 0,
    photos: 0,
    filesCopied: 0,
    filesKept: 0,
    filesRemoved: 0,
  };
  for (const map of maps) {
    await copyMap(from, to, map, fromOwner, toOwner, summary);
  }
  return summary;
}
