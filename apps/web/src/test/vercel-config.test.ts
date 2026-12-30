import { execFile } from "node:child_process";
import {
  mkdirSync,
  mkdtempSync,
  readFileSync,
  rmSync,
  writeFileSync,
} from "node:fs";
import { createRequire } from "node:module";
import { tmpdir } from "node:os";
import { dirname, join, resolve } from "node:path";
import { promisify } from "node:util";

import { afterEach, beforeEach, expect, it } from "vitest";

const run = promisify(execFile);
const require = createRequire(import.meta.url);
const configFile = resolve(import.meta.dirname, "../../vercel.json");

let project: string;

beforeEach(() => {
  project = mkdtempSync(join(tmpdir(), "vercel-config-"));
});

afterEach(() => {
  rmSync(project, { recursive: true, force: true });
});

// Only a deploy reads vercel.json, so a mistake in it would otherwise show up after merging.
it("vercel.json is accepted by the Vercel CLI and keeps static files ahead of the app", async () => {
  const config = JSON.parse(readFileSync(configFile, "utf8")) as object;
  const write = (file: string, content: string) => {
    mkdirSync(dirname(join(project, file)), { recursive: true });
    writeFileSync(join(project, file), content);
  };
  // An empty project with our settings: the build itself is covered elsewhere.
  write(
    "vercel.json",
    JSON.stringify({ ...config, installCommand: "", buildCommand: "" }),
  );
  write(
    ".vercel/project.json",
    JSON.stringify({
      projectId: "prj_test",
      orgId: "team_test",
      settings: { framework: null },
    }),
  );
  write("package.json", JSON.stringify({ private: true }));
  write("api/ssr.ts", "export default () => new Response();");
  write("dist/admin/index.html", "");

  const { bin } = require("vercel/package.json") as {
    bin: Record<string, string>;
  };
  const cli = join(dirname(require.resolve("vercel/package.json")), bin.vercel);
  await run(process.execPath, [cli, "build", "--prod", "--yes"], {
    cwd: project,
    env: { ...process.env, VERCEL_TELEMETRY_DISABLED: "1" },
  });

  const output = JSON.parse(
    readFileSync(join(project, ".vercel/output/config.json"), "utf8"),
  ) as { routes: { handle?: string; dest?: string }[] };
  const files = output.routes.findIndex((r) => r.handle === "filesystem");
  const app = output.routes.findIndex((r) => r.dest === "/api/ssr");
  expect(files).toBeGreaterThanOrEqual(0);
  expect(app).toBeGreaterThan(files);
}, 60_000);
