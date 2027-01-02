import { readdirSync, readFileSync } from "node:fs";
import path from "node:path";

import { audiencePaths, storyPaths } from "@curolia/site/content";
import { describe, expect, it } from "vitest";
import { parsePublicProfilePathname } from "./profile-route";

const src = path.resolve(import.meta.dirname, "..");
const migrations = path.resolve(
  src,
  "../../../packages/supabase/supabase/migrations",
);

/** The names in `private.reserved_profile_names`, from the migrations that add them. */
function reservedNames(): Set<string> {
  const names = readdirSync(migrations)
    .map((file) => readFileSync(path.join(migrations, file), "utf8"))
    .flatMap((sql) => [
      ...sql.matchAll(/insert into private\.reserved_profile_names[^;]*;/g),
    ])
    .map(([statement]) => statement.replace(/select name, '[a-z]+'/, ""))
    .flatMap((statement) => [...statement.matchAll(/'([a-z0-9-]+)'/g)])
    .map(([, name]) => name!);
  return new Set(names);
}

/** The first part of every address the app has a route for, without `:profileSlug`. */
function pageNames(): string[] {
  const routes = ["App.tsx", "routes/app-shell-routes.tsx"]
    .map((file) => readFileSync(path.join(src, file), "utf8"))
    .flatMap((code) => [...code.matchAll(/path="\/?([a-z][^"/]*)/g)])
    .map(([, name]) => name!);
  const pages = [...audiencePaths, ...storyPaths].map(
    (page) => page.split("/")[1]!,
  );
  const files = readdirSync(path.join(src, "../public"), {
    withFileTypes: true,
  })
    // A profile URL has no dots, so `.well-known` needs no reserving.
    .filter((entry) => entry.isDirectory() && !entry.name.includes("."))
    .map((entry) => entry.name);
  return [...new Set([...routes, ...pages, ...files])];
}

describe("reserved profile names", () => {
  it("finds the pages", () => {
    expect(pageNames()).toEqual(
      expect.arrayContaining(["login", "settings", "for", "stories", "admin"]),
    );
  });

  // A name that is missing needs a migration that adds it to private.reserved_profile_names.
  it("holds every page of the site, so that no profile can have its address", () => {
    const reserved = reservedNames();
    expect(pageNames().filter((name) => !reserved.has(name))).toEqual([]);
  });

  it("holds every name that is never read as a profile", () => {
    const code = readFileSync(path.join(src, "lib/profile-route.ts"), "utf8");
    const skipped = [
      ...code
        .slice(code.indexOf("new Set(["), code.indexOf("]);"))
        .matchAll(/"([a-z-]+)"/g),
    ].map(([, name]) => name!);
    expect(skipped).toContain("login");
    expect(parsePublicProfilePathname("/login")).toBeNull();
    const reserved = reservedNames();
    expect(skipped.filter((name) => !reserved.has(name))).toEqual([]);
  });
});
