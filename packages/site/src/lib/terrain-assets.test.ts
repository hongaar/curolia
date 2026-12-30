import { readFileSync } from "node:fs";
import { resolve } from "node:path";

import { describe, expect, it } from "vitest";

import { outputs } from "../../scripts/generate-terrain";

describe("generated contour map files", () => {
  for (const [file, render] of Object.entries(outputs)) {
    it(`${file} is up to date (npm run generate:terrain -w @curolia/site)`, () => {
      // Tests run from the package folder.
      const committed = readFileSync(resolve(process.cwd(), file), "utf8");
      expect(committed).toBe(render());
    });
  }
});
