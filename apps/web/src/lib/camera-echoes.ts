const MAX_PENDING = 50;

/**
 * Cameras the map reported itself, waiting to come back through the URL.
 *
 * The page writes each camera to the URL after a short delay, so an older one
 * can come back when the map has already moved on. Comparing with only the
 * latest report would mistake it for outside navigation and fly the map back.
 */
export class CameraEchoes {
  private pending: string[] = [];

  /** The map came to rest at the camera with this key. */
  report(key: string): void {
    this.pending.push(key);
    if (this.pending.length > MAX_PENDING) this.pending.shift();
  }

  /** Whether the URL's camera is one the map reported, and forget older ones. */
  consume(key: string): boolean {
    const index = this.pending.indexOf(key);
    if (index === -1) return false;
    this.pending.splice(0, index + 1);
    return true;
  }
}
