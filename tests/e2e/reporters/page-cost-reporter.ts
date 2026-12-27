import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

import type { Reporter, TestCase, TestResult } from "@playwright/test/reporter";

import type { PageCost, PageMeasurement } from "../bench/measure-page.ts";

type Row = PageMeasurement & { limit: PageCost };

const e2eDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const resultPath = path.resolve(e2eDir, "../.metrics/page-cost.json");

const COLUMNS: [keyof PageCost, string][] = [
  ["jsKb", "JS (KB)"],
  ["cssKb", "CSS (KB)"],
  ["apiRequests", "API requests"],
  ["duplicateApiRequests", "Repeated requests"],
  ["markers", "Markers"],
];

function cell(value: number, limit: number): string {
  return value > limit ? `🔴 **${value}** / ${limit}` : `${value} / ${limit}`;
}

function renderMarkdown(rows: Map<string, Row>): string {
  const headers = [
    "Page",
    ...COLUMNS.map(([, label]) => label),
    "First paint (ms)",
    "Script (ms)",
    "Layout (ms)",
  ];
  return [
    "## Page cost (production build)",
    "",
    "Each count is shown as measured / limit. Times depend on the runner and are for information only.",
    "",
    `| ${headers.join(" | ")} |`,
    `| --- |${" ---: |".repeat(headers.length - 1)}`,
    ...[...rows].map(
      ([name, { cost, limit, timings }]) =>
        `| ${[
          name,
          ...COLUMNS.map(([key]) => cell(cost[key], limit[key])),
          timings.firstPaintMs,
          timings.scriptMs,
          timings.layoutMs,
        ].join(" | ")} |`,
    ),
    "",
  ].join("\n");
}

class PageCostReporter implements Reporter {
  private readonly rows = new Map<string, Row>();

  onTestEnd(test: TestCase, result: TestResult): void {
    const found = result.annotations.find((a) => a.type === "page-cost");
    if (found?.description) {
      this.rows.set(test.title, JSON.parse(found.description) as Row);
    }
  }

  onEnd(): void {
    if (this.rows.size === 0) return;
    const markdown = renderMarkdown(this.rows);
    console.log(`\n${markdown}`);
    fs.mkdirSync(path.dirname(resultPath), { recursive: true });
    fs.writeFileSync(
      resultPath,
      `${JSON.stringify(Object.fromEntries(this.rows), null, 2)}\n`,
    );
    const summaryPath = process.env.GITHUB_STEP_SUMMARY;
    if (summaryPath) fs.appendFileSync(summaryPath, `\n${markdown}`);
  }
}

export default PageCostReporter;
