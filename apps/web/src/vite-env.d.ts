/// <reference types="vite/client" />

interface ImportMetaEnv {
  readonly VITE_SUPABASE_URL: string;
  /** Public REST API base URL (defaults to the Supabase `api` function). */
  readonly VITE_PUBLIC_API_URL?: string;
  readonly VITE_SUPABASE_PUBLISHABLE_KEY: string;
  readonly VITE_APP_VERSION: string;
  readonly VITE_UMAMI_WEBSITE_ID?: string;
  readonly VITE_UMAMI_SCRIPT_URL?: string;
  readonly VITE_BUGSINK_DSN?: string;
  /** Cloudflare Turnstile site key. Without it, the sign-in forms have no captcha. */
  readonly VITE_TURNSTILE_SITE_KEY?: string;
  /** `supabase` shows resized images, see `lib/image-resizing.ts`. */
  readonly VITE_IMAGE_RESIZING?: string;
  /** The website that shows the same database as the app, see `lib/site-origin.ts`. */
  readonly VITE_SITE_ORIGIN?: string;
  /** Feature flags, see `lib/feature-flags.ts`. */
  readonly [flag: `VITE_FEATURE_${string}`]: string | undefined;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}

declare global {
  interface Window {
    curoliaUmamiBeforeSend?: (
      type: string,
      payload: Record<string, unknown>,
    ) => Record<string, unknown>;
    umami?: {
      track: (
        event?:
          | string
          | ((props: Record<string, unknown>) => Record<string, unknown>),
        data?: Record<string, unknown>,
      ) => void;
    };
  }
}

export {};
