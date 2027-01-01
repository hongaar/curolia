import { exampleFor, resolveRef } from "@curolia/api/openapi";

import type { ApiEndpoint } from "./api-reference";

/**
 * An endpoint's fields and examples as text, for the web's dialog and the Android app's own
 * screen. Apart from `api-reference.ts`, so that the web loads it with the dialog only.
 */

type Node = Record<string, unknown>;

export type ApiField = {
  name: string;
  type: string;
  required: boolean;
  description?: string;
};

export type ApiEndpointDetails = {
  summary: string;
  request: string;
  parameters: ApiField[];
  body: { fields: ApiField[]; example: string } | null;
  responses: { status: string; description: string; example: string | null }[];
  errorExample: string;
};

const json = (v: unknown) => JSON.stringify(v, null, 2);

function bodySchema(node: unknown): unknown {
  const content = resolveRef(node).content as Node | undefined;
  return (content?.["application/json"] as Node | undefined)?.schema;
}

function typeLabel(node: unknown): string {
  const s = resolveRef(node);
  const ref = (node as Node)?.$ref;
  if (typeof ref === "string") return ref.split("/").pop() ?? "object";
  const t = Array.isArray(s.type)
    ? s.type.join(" | ")
    : String(s.type ?? "any");
  if (Array.isArray(s.enum)) return s.enum.map((e) => `"${e}"`).join(" | ");
  return s.format ? `${t} (${s.format})` : t;
}

function schemaFields(node: unknown): ApiField[] {
  const s = resolveRef(node);
  const required = (s.required as string[] | undefined) ?? [];
  return Object.entries((s.properties ?? {}) as Node).map(([name, prop]) => ({
    name,
    type: typeLabel(prop),
    required: required.includes(name),
    description: resolveRef(prop).description as string | undefined,
  }));
}

function curlExample(e: ApiEndpoint, baseUrl: string, body: unknown): string {
  const path = e.path
    .replace("{mapId}", "6f1d2c3b-4a59-4e8f-9b7a-1c2d3e4f5a6b")
    .replace("{pinId}", "9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d")
    .replace("{pluginId}", "poi");
  const lines = [
    `curl -X ${e.method} ${baseUrl}${path}`,
    `  -H "Authorization: Bearer $CUROLIA_API_KEY"`,
  ];
  if (body !== undefined) {
    lines.push(`  -H "Content-Type: application/json"`);
    lines.push(`  -d '${JSON.stringify(body)}'`);
  }
  return lines.join(" \\\n");
}

/** Request/response reference for one OpenAPI operation. */
export function describeEndpoint(
  endpoint: ApiEndpoint,
  baseUrl: string,
): ApiEndpointDetails {
  const op = endpoint.operation;
  const parameters = [
    ...endpoint.pathParameters,
    ...((op.parameters as unknown[] | undefined) ?? []),
  ].map((node) => {
    const p = resolveRef(node);
    return {
      name: `${String(p.name)} (${String(p.in)})`,
      type: typeLabel(p.schema),
      required: p.required === true,
      description: p.description as string | undefined,
    };
  });
  const schema = op.requestBody ? bodySchema(op.requestBody) : undefined;
  const example = schema ? exampleFor(schema) : undefined;
  return {
    summary:
      String(op.summary ?? "") +
      (op.description ? ` — ${String(op.description)}` : ""),
    request: curlExample(endpoint, baseUrl, example),
    parameters,
    body: schema
      ? { fields: schemaFields(schema), example: json(example) }
      : null,
    responses: Object.entries((op.responses ?? {}) as Node).map(
      ([status, response]) => {
        const answer = bodySchema(response);
        return {
          status,
          description: String(resolveRef(response).description ?? ""),
          example:
            answer && status.startsWith("2") ? json(exampleFor(answer)) : null,
        };
      },
    ),
    errorExample: json(exampleFor({ $ref: "#/components/schemas/Error" })),
  };
}
