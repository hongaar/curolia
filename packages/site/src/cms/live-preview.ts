/**
 * The page side of the editor's live preview. The editor at `/admin` shows a
 * page of ours in a frame and sends it the unsaved entry after every change.
 * Protocol: https://sveltiacms.app/docs/api/live-preview
 */

export type PreviewDraft = {
  /** Name of the collection in `admin/config.yml`. */
  collection: string;
  /** Name of the file, for a collection of fixed files. */
  file?: string;
  /** Name of the entry's file, for other collections. A new entry has none. */
  slug?: string;
  /** The values of the fields, as they would be saved. */
  data: Record<string, unknown>;
};

type DraftAsset = { url?: string; file?: Blob };

type EditorMessage = {
  type?: string;
  collection?: string;
  file?: string;
  slug?: string;
  data?: Record<string, unknown>;
  assets?: DraftAsset[];
  keyPath?: string;
};

/**
 * Replaces the addresses of photos that are not saved yet. The editor names
 * them with addresses only it can load, and sends the files along.
 */
function withDraftAssets<T>(
  value: T,
  assets: DraftAsset[],
  cache: Map<string, string>,
): T {
  if (typeof value === "string") {
    if (!value.startsWith("blob:")) return value;
    const cached = cache.get(value);
    if (cached) return cached as T;
    const file = assets.find((asset) => asset.url === value)?.file;
    if (!file) return value;
    const url = URL.createObjectURL(file);
    cache.set(value, url);
    return url as T;
  }
  if (Array.isArray(value)) {
    return value.map((item) => withDraftAssets(item, assets, cache)) as T;
  }
  if (value && typeof value === "object") {
    return Object.fromEntries(
      Object.entries(value).map(([key, item]) => [
        key,
        withDraftAssets(item, assets, cache),
      ]),
    ) as T;
  }
  return value;
}

let latest: PreviewDraft | null = null;
let connected = false;
const listeners = new Set<() => void>();

/** Tells the editor this page is ready. It may hear that only once. */
function connect(): void {
  if (connected || window.parent === window) return;
  connected = true;

  const channel = new MessageChannel();
  const port = channel.port1;
  const assetUrls = new Map<string, string>();

  port.onmessage = ({ data }: MessageEvent<EditorMessage | null>) => {
    if (!data) return;
    if (data.type === "sveltia-cms:ping") {
      port.postMessage({ type: "sveltia-cms:pong" });
    } else if (data.type === "sveltia-cms:entry" && data.collection) {
      latest = {
        collection: data.collection,
        file: data.file,
        slug: data.slug,
        data: withDraftAssets(data.data ?? {}, data.assets ?? [], assetUrls),
      };
      for (const listener of listeners) listener();
    } else if (data.type === "sveltia-cms:scroll-to" && data.keyPath) {
      document
        .querySelector(`[data-key-path="${CSS.escape(data.keyPath)}"]`)
        ?.scrollIntoView({ behavior: "smooth", block: "center" });
    }
  };

  // The frame has no origin of its own, so the editor cannot be named here.
  // Nothing private is sent: only that the page is ready.
  window.parent.postMessage({ type: "sveltia-cms:ready", version: 1 }, "*", [
    channel.port2,
  ]);
}

/** For `useSyncExternalStore`: calls `listener` when the editor sends a draft. */
export function subscribeToDraft(listener: () => void): () => void {
  listeners.add(listener);
  connect();
  return () => listeners.delete(listener);
}

/** The entry being edited, or null until the editor has sent one. */
export function currentDraft(): PreviewDraft | null {
  return latest;
}
