#!/usr/bin/env tsx
/**
 * Copies someone's own maps from production to staging. Started by hand with
 * `.github/workflows/copy-maps-to-staging.yml`; see Staging in README.md.
 * Production is only read.
 */
import { createClient } from "@supabase/supabase-js";

import { copyMaps, readOnlyFetch } from "./copy-maps.mts";

/** Written out, so that no setting can make this write anywhere else. */
const STAGING_REF = "wtezvgcnjfubjrsvjlmb";

type ApiKey = { name: string; type?: string | null; api_key?: string | null };

function requireEnv(name: string): string {
  const value = process.env[name]?.trim();
  if (!value) throw new Error(`${name} is not set.`);
  return value;
}

async function secretKey(ref: string): Promise<string> {
  const response = await fetch(
    `https://api.supabase.com/v1/projects/${ref}/api-keys?reveal=true`,
    {
      headers: {
        Authorization: `Bearer ${requireEnv("SUPABASE_ACCESS_TOKEN")}`,
      },
    },
  );
  if (!response.ok) {
    throw new Error(`Supabase answered ${response.status} for its API keys.`);
  }
  const keys = (await response.json()) as ApiKey[];
  const key =
    keys.find(({ type, api_key }) => type === "secret" && api_key) ??
    keys.find(({ name, api_key }) => name === "service_role" && api_key);
  if (!key?.api_key) throw new Error("The project has no secret API key.");
  // Hides the key should it ever end up in the workflow's log.
  if (process.env.GITHUB_ACTIONS) console.log(`::add-mask::${key.api_key}`);
  return key.api_key;
}

async function project(ref: string, fetcher?: typeof fetch) {
  const url = `https://${ref}.supabase.co`;
  const client = createClient(url, await secretKey(ref), {
    auth: { autoRefreshToken: false, persistSession: false },
    global: fetcher ? { fetch: fetcher } : {},
  });
  return { url, client };
}

const productionRef = requireEnv("PRODUCTION_SUPABASE_REF");
if (productionRef === STAGING_REF) {
  throw new Error("PRODUCTION_SUPABASE_REF is the staging project.");
}
const summary = await copyMaps(
  await project(productionRef, readOnlyFetch()),
  await project(STAGING_REF),
  requireEnv("STAGING_PROFILE"),
);
console.log(
  `Copied ${summary.maps} maps with ${summary.pins} pins and ${summary.photos} photos. ` +
    `Photo files: ${summary.filesCopied} copied, ${summary.filesKept} already there, ${summary.filesRemoved} removed.`,
);
