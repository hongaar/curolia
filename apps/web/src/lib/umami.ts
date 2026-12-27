import { matchSpaPageMeta } from "@/ssr/seo";

const websiteId = import.meta.env.VITE_UMAMI_WEBSITE_ID?.trim();
const scriptUrl =
  import.meta.env.VITE_UMAMI_SCRIPT_URL?.trim() ||
  "https://cloud.umami.is/script.js";

/** Page titles carry map, pin and profile names; only send generic ones to analytics. */
export function redactUmamiTitle(
  _type: string,
  payload: Record<string, unknown>,
): Record<string, unknown> {
  if (typeof payload.title !== "string") return payload;
  const url = typeof payload.url === "string" ? payload.url : "";
  const { pathname } = new URL(url, window.location.origin);
  const generic = matchSpaPageMeta(pathname)?.title;
  // No SPA meta means a public marketing page, whose title is safe to keep.
  return generic ? { ...payload, title: generic } : payload;
}

let scriptLoad: Promise<void> | null = null;

export function isUmamiEnabled(): boolean {
  return Boolean(websiteId);
}

function loadUmamiScript(): Promise<void> {
  if (!websiteId || typeof document === "undefined") {
    return Promise.resolve();
  }

  if (scriptLoad) {
    return scriptLoad;
  }

  scriptLoad = new Promise((resolve, reject) => {
    const existing = document.querySelector<HTMLScriptElement>(
      `script[data-website-id="${websiteId}"]`,
    );
    if (existing) {
      if (existing.dataset.loaded === "true") {
        resolve();
        return;
      }
      existing.addEventListener("load", () => resolve(), { once: true });
      existing.addEventListener(
        "error",
        () => reject(new Error("Umami script failed to load")),
        { once: true },
      );
      return;
    }

    const script = document.createElement("script");
    script.defer = true;
    script.src = scriptUrl;
    script.dataset.websiteId = websiteId;
    script.setAttribute("data-website-id", websiteId);
    window.curoliaUmamiBeforeSend = redactUmamiTitle;
    script.setAttribute("data-before-send", "curoliaUmamiBeforeSend");
    script.addEventListener(
      "load",
      () => {
        script.dataset.loaded = "true";
        resolve();
      },
      { once: true },
    );
    script.addEventListener(
      "error",
      () => reject(new Error("Umami script failed to load")),
      { once: true },
    );
    document.head.appendChild(script);
  });

  return scriptLoad;
}

export function initUmami(): void {
  void loadUmamiScript().catch((error) => {
    console.warn("Umami analytics failed to load", error);
  });
}

export async function trackUmamiPageview(url: string): Promise<void> {
  if (!websiteId) {
    return;
  }

  try {
    await loadUmamiScript();
    window.umami?.track((props) => ({ ...props, url }));
  } catch (error) {
    console.warn("Umami pageview failed", error);
  }
}
