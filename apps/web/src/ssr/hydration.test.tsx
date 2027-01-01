// @vitest-environment node
import { audiencePaths, storyPaths } from "@curolia/site/content";
import { JSDOM } from "jsdom";
import { act } from "react";
import { afterAll, beforeAll, describe, expect, it, vi } from "vitest";

import { HYDRATE_ATTRIBUTE } from "@/lib/hydrate-attribute";
import { matchSsrRoute, SSR_STATIC_PATHNAMES } from "@/ssr/routes";

const ORIGIN = "https://curolia.com";
const template =
  '<html><head><title>x</title></head><body><div id="root"></div></body></html>';
const paths = [...SSR_STATIC_PATHNAMES, ...audiencePaths, ...storyPaths];

const serverHtml = new Map<string, string>();

async function renderOnServer() {
  // Code that asks whether there is a window must get the server's answer.
  expect(typeof window).toBe("undefined");
  const { renderSsrRoute } = await import("@/ssr/render");
  for (const path of paths) {
    const match = matchSsrRoute(path);
    const result =
      match && (await renderSsrRoute(match, path, ORIGIN, template));
    serverHtml.set(path, result?.html ?? "");
  }
}

function openBrowser() {
  const { window } = new JSDOM("", { url: ORIGIN, pretendToBeVisual: true });
  window.scrollTo = () => {};
  window.matchMedia = () =>
    Object.assign(new window.EventTarget(), {
      matches: false,
      media: "",
      onchange: null,
      addListener: () => {},
      removeListener: () => {},
    }) as MediaQueryList;
  class Observer {
    observe() {}
    unobserve() {}
    disconnect() {}
  }
  const globals = {
    window,
    document: window.document,
    navigator: window.navigator,
    location: window.location,
    localStorage: window.localStorage,
    sessionStorage: window.sessionStorage,
    Node: window.Node,
    Element: window.Element,
    HTMLElement: window.HTMLElement,
    MutationObserver: window.MutationObserver,
    getComputedStyle: window.getComputedStyle,
    requestAnimationFrame: window.requestAnimationFrame,
    cancelAnimationFrame: window.cancelAnimationFrame,
    IntersectionObserver: Observer,
    ResizeObserver: Observer,
    IS_REACT_ACT_ENVIRONMENT: true,
  };
  for (const [name, value] of Object.entries(globals)) {
    vi.stubGlobal(name, value);
  }
  Object.assign(window, {
    IntersectionObserver: Observer,
    ResizeObserver: Observer,
  });
  // The app is loaded again, now that there is a window.
  vi.resetModules();
}

/** What React has to say when the app takes over the server's page. */
async function hydrationErrors(path: string): Promise<string[]> {
  const [{ hydrateRoot }, { BrowserRouter }, { QueryClient }, { AppRoot }] =
    await Promise.all([
      import("react-dom/client"),
      import("react-router-dom"),
      import("@tanstack/react-query"),
      import("@/app-root"),
    ]);
  window.history.replaceState(null, "", path);
  document.documentElement.innerHTML = serverHtml.get(path) ?? "";
  const rootEl = document.getElementById("root");
  if (!rootEl?.hasAttribute(HYDRATE_ATTRIBUTE)) return ["not hydrated"];

  const errors: string[] = [];
  const consoleError = vi
    .spyOn(console, "error")
    .mockImplementation((...args: unknown[]) => {
      errors.push(args.map(String).join(" "));
    });
  await act(async () => {
    const root = hydrateRoot(
      rootEl,
      <AppRoot
        queryClient={new QueryClient()}
        router={(routes) => <BrowserRouter>{routes}</BrowserRouter>}
      />,
      { onRecoverableError: (error) => errors.push(String(error)) },
    );
    unmount = () => root.unmount();
  });
  await act(async () => unmount());
  consoleError.mockRestore();
  return errors;
}

let unmount = () => {};

// Loading the whole app, once as the server and once as the browser, takes
// over ten seconds on a busy machine.
const LOAD_TIMEOUT = 60_000;

describe("server-rendered pages", { timeout: LOAD_TIMEOUT }, () => {
  beforeAll(async () => {
    await renderOnServer();
    openBrowser();
  }, LOAD_TIMEOUT);
  afterAll(() => vi.unstubAllGlobals());

  it.each(paths)("the app takes over %s without changing it", async (path) => {
    expect(await hydrationErrors(path)).toEqual([]);
  });
});
