import type { KnipConfig } from "knip";

/**
 * `npm run packages:check` fails on packages that are listed but not used, and on packages that are
 * used but not listed. Every exception below says why Knip cannot see the use by itself. Unused
 * files and exports are not checked.
 */
export default {
  include: ["dependencies", "unlisted", "binaries", "unresolved"],
  // An exception that is no longer needed fails the check too.
  treatConfigHintsAsErrors: true,
  ignoreDependencies: [
    // Edge Functions name their packages in the import itself ("jsr:…", "npm:…"), for Deno.
    "jsr",
    "npm",
  ],
  compilers: {
    // Fonts are loaded from stylesheets: @import "package" and url("package/file").
    css: (text: string) =>
      [
        ...text.matchAll(/@import\s+["']((?!https?:)[^"']+)["']/g),
        ...text.matchAll(/url\(\s*["']((?!https?:|data:|[./#])[^"']+)["']/g),
      ]
        .map(([, source]) => `import "${source}";`)
        .join("\n"),
  },
  workspaces: {
    "apps/web": {
      // scripts/upload-source-maps.sh starts it; Knip does not read shell scripts.
      ignoreDependencies: ["@sentry/cli"],
    },
    "packages/brand": {
      // generate-native.mjs starts its program from node_modules/.bin.
      ignoreDependencies: ["@capacitor/assets"],
    },
    "packages/supabase": {
      // sync-plugins.mjs starts it from node_modules/.bin.
      ignoreDependencies: ["tsx"],
    },
    "tests/e2e": {
      // The Playwright config needs a running Supabase to load, so its files are named here.
      playwright: {
        config: [],
        entry: [
          "playwright*.config.ts",
          "global-setup.ts",
          "reporters/*.ts",
          "{specs,bench}/**/*.spec.ts",
        ],
      },
    },
  },
} satisfies KnipConfig;
