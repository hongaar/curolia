const inFlightByScope = new WeakMap<object, Map<string, Promise<unknown>>>();

/**
 * Run `load` once for callers that ask for the same `key` while it is pending.
 * Results are not kept after the promise settles. `scope` (such as the API
 * client) keeps callers with different credentials apart.
 */
export function shareInFlight<T>(
  scope: object,
  key: string,
  load: () => Promise<T>,
): Promise<T> {
  let pending = inFlightByScope.get(scope);
  if (!pending) {
    pending = new Map();
    inFlightByScope.set(scope, pending);
  }

  const existing = pending.get(key);
  if (existing) return existing as Promise<T>;

  const forKey = pending;
  const promise = load().finally(() => {
    forKey.delete(key);
  });
  pending.set(key, promise);
  return promise;
}
