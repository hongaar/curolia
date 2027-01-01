import { useLayoutEffect, useState } from "react";

import { cn } from "../../lib/utils";
import styles from "./loading-splash.module.css";
import { splashAge, startSplash } from "./splash-clock";

const SHOW_LOGO_AFTER_MS = 200;

function logoPulse(age: number): number | null {
  return age < SHOW_LOGO_AFTER_MS ? null : age - SHOW_LOGO_AFTER_MS;
}

export type CuroliaLoadingSplashProps = {
  /** Screen-reader status message while loading. */
  statusLabel?: string;
  /** When true, splash fills the parent viewport instead of inline. */
  fill?: boolean;
};

export function CuroliaLoadingSplash({
  statusLabel = "Loading",
  fill = false,
}: CuroliaLoadingSplashProps) {
  // How far the logo's pulse is, or null while it is too early to show the logo.
  const [pulse, setPulse] = useState(() => logoPulse(splashAge()));

  // Before the splash it replaces counts as gone, and before the browser draws.
  useLayoutEffect(() => {
    const gone = startSplash();
    const wait = SHOW_LOGO_AFTER_MS - splashAge();
    const id = window.setTimeout(
      () => setPulse((now) => now ?? 0),
      Math.max(0, wait),
    );
    return () => {
      window.clearTimeout(id);
      gone();
    };
  }, []);

  return (
    <div
      className={cn(styles.root, fill && styles.fill)}
      role="status"
      aria-busy="true"
      aria-live="polite"
    >
      <span className="srOnly">{statusLabel}</span>
      <div className={styles.logoWrap}>
        {pulse !== null ? (
          <img
            src="/logo.svg"
            alt=""
            width={96}
            height={96}
            decoding="sync"
            className={cn(styles.logo, styles.logoMotion, "splashPulse")}
            style={{ animationDelay: `${-pulse}ms` }}
            aria-hidden
          />
        ) : null}
      </div>
    </div>
  );
}
