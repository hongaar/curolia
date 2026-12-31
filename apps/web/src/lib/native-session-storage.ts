import { Capacitor, registerPlugin } from "@capacitor/core";

type SessionPlugin = {
  get(): Promise<{ value?: string }>;
  set(options: { value: string }): Promise<void>;
  remove(): Promise<void>;
};

type AuthStorage = {
  getItem(key: string): Promise<string | null>;
  setItem(key: string, value: string): Promise<void>;
  removeItem(key: string): Promise<void>;
};

/**
 * In the Android app the session lives in native code, which web and native screens share and
 * which alone refreshes it (`SessionStore.kt`). Every read gets a session that is good for
 * minutes, so supabase-js must not refresh by itself there: see `nativeSessionAuthOptions`.
 */
export function nativeSessionStorage(
  sessionKey: string,
  plugin: SessionPlugin = registerPlugin<SessionPlugin>("Session"),
  fallback: Pick<Storage, "getItem" | "setItem" | "removeItem"> = localStorage,
): AuthStorage {
  return {
    async getItem(key) {
      if (key !== sessionKey) return fallback.getItem(key);
      return (await plugin.get()).value ?? null;
    },
    async setItem(key, value) {
      if (key !== sessionKey) return fallback.setItem(key, value);
      await plugin.set({ value });
    },
    async removeItem(key) {
      if (key !== sessionKey) return fallback.removeItem(key);
      await plugin.remove();
    },
  };
}

/** The key supabase-js keeps a project's session under. */
export function sessionStorageKey(supabaseUrl: string): string {
  return `sb-${new URL(supabaseUrl).hostname.split(".")[0]}-auth-token`;
}

/** Auth options for `createClient`: the browser's own storage, or native storage in the Android app. */
export function sessionAuthOptions(
  supabaseUrl: string,
  platform: string = Capacitor.getPlatform(),
) {
  if (platform !== "android") return { autoRefreshToken: true };
  const storageKey = sessionStorageKey(supabaseUrl);
  return {
    autoRefreshToken: false,
    storageKey,
    storage: nativeSessionStorage(storageKey),
  };
}
