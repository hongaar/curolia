/**
 * Signed URLs for the private `pin-photos` bucket, reused across renders and
 * page loads.
 *
 * Every `createSignedUrls` call mints a new token, and both the browser HTTP
 * cache and the Supabase CDN key on the full URL — so re-signing on each load
 * re-downloads every photo. Instead we keep one URL per storage path (in memory
 * and `localStorage`) and only re-sign when it is close to expiring. Storage
 * answers signed requests with `Expires` set to the token expiry, so the token
 * lifetime is also the browser cache lifetime.
 */

const PHOTO_URL_CACHE_KEY = "curolia:pin-photo-urls:v1";

/** Token lifetime requested from Storage. */
export const PHOTO_URL_TTL_SECONDS = 7 * 24 * 60 * 60;
/** Re-sign when less than this remains, so a URL never expires mid-session. */
const REFRESH_MARGIN_MS = 24 * 60 * 60 * 1000;

type Entry = { url: string; expiresAt: number };

let memory: Map<string, Entry> | null = null;
const inflight = new Map<string, Promise<string | null>>();

function storage(): Storage | null {
  try {
    return typeof localStorage === "undefined" ? null : localStorage;
  } catch {
    return null;
  }
}

function load(now: number): Map<string, Entry> {
  if (memory) return memory;
  memory = new Map();
  try {
    const raw = storage()?.getItem(PHOTO_URL_CACHE_KEY);
    const parsed = raw ? (JSON.parse(raw) as Record<string, Entry>) : {};
    for (const [path, entry] of Object.entries(parsed)) {
      if (
        typeof entry?.url === "string" &&
        typeof entry.expiresAt === "number" &&
        entry.expiresAt > now
      ) {
        memory.set(path, entry);
      }
    }
  } catch {
    // Corrupt or unavailable storage: start empty.
  }
  return memory;
}

let persistTimer: ReturnType<typeof setTimeout> | undefined;

/** Writes soon, once for a burst of changes: the whole cache is written each time. */
function persistSoon(cache: Map<string, Entry>) {
  persistTimer ??= setTimeout(() => {
    persistTimer = undefined;
    persist(cache, Date.now());
  }, 1000);
}

function persist(cache: Map<string, Entry>, now: number) {
  const out: Record<string, Entry> = {};
  for (const [path, entry] of cache) {
    if (entry.expiresAt > now) out[path] = entry;
  }
  try {
    storage()?.setItem(PHOTO_URL_CACHE_KEY, JSON.stringify(out));
  } catch {
    // Quota exceeded or storage disabled: the in-memory cache still works.
  }
}

function freshUrl(cache: Map<string, Entry>, path: string, now: number) {
  const entry = cache.get(path);
  return entry && entry.expiresAt - now > REFRESH_MARGIN_MS ? entry.url : null;
}

type SignPaths = (
  paths: string[],
  seconds: number,
) => Promise<Record<string, string>>;

/**
 * Signed URLs by path. Reuses cached URLs that are not near expiry, signs the
 * rest in one request, and shares in-flight requests so concurrent callers get
 * the same URL.
 */
export async function cachedPhotoUrls(
  paths: string[],
  sign: SignPaths,
): Promise<Record<string, string>> {
  const now = Date.now();
  const cache = load(now);
  const out: Record<string, string> = {};
  const waiting: Promise<void>[] = [];
  const toSign: string[] = [];

  for (const path of new Set(paths)) {
    const cached = freshUrl(cache, path, now);
    if (cached) {
      out[path] = cached;
      continue;
    }
    const pending = inflight.get(path);
    if (pending) {
      waiting.push(
        pending.then((url) => {
          if (url) out[path] = url;
        }),
      );
      continue;
    }
    toSign.push(path);
  }

  if (toSign.length > 0) {
    const batch = sign(toSign, PHOTO_URL_TTL_SECONDS)
      .catch((error: unknown): Record<string, string> => {
        console.error("Could not sign photo URLs", error);
        return {};
      })
      .then((signed) => {
        const urls = new Map(Object.entries(signed));
        const expiresAt = now + PHOTO_URL_TTL_SECONDS * 1000;
        for (const [path, url] of urls) cache.set(path, { url, expiresAt });
        persist(cache, Date.now());
        return urls;
      });

    for (const path of toSign) {
      const perPath = batch.then((urls) => urls.get(path) ?? null);
      inflight.set(path, perPath);
      void perPath.finally(() => {
        if (inflight.get(path) === perPath) inflight.delete(path);
      });
    }

    const urls = await batch;
    for (const [path, url] of urls) out[path] = url;
  }

  await Promise.all(waiting);
  return out;
}

/** The address kept under a key, when it still works for a while. */
export function knownUrl(key: string): string | null {
  const now = Date.now();
  return freshUrl(load(now), key, now);
}

/** One address under a key of its own, for addresses that are signed one by one. */
export function cachedUrl(
  key: string,
  sign: (seconds: number) => Promise<string>,
): Promise<string | null> {
  const known = knownUrl(key);
  if (known) return Promise.resolve(known);
  const pending = inflight.get(key);
  if (pending) return pending;

  const now = Date.now();
  const cache = load(now);
  const signing = sign(PHOTO_URL_TTL_SECONDS)
    .then(
      (url) => {
        cache.set(key, { url, expiresAt: now + PHOTO_URL_TTL_SECONDS * 1000 });
        // Not the cache of someone who has signed out meanwhile.
        if (cache === memory) persistSoon(cache);
        return url;
      },
      (error: unknown) => {
        console.error("Could not sign photo URL", error);
        return null;
      },
    )
    .finally(() => {
      if (inflight.get(key) === signing) inflight.delete(key);
    });
  inflight.set(key, signing);
  return signing;
}

/** Forget all cached signed URLs (e.g. on sign-out). */
export function clearPhotoUrlCache() {
  memory = new Map();
  clearTimeout(persistTimer);
  persistTimer = undefined;
  inflight.clear();
  try {
    storage()?.removeItem(PHOTO_URL_CACHE_KEY);
  } catch {
    // ignore
  }
}
