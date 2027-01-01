import { openApiDocument } from "@curolia/api/openapi";

/**
 * The endpoints of the public REST API by subject, worked out from the OpenAPI document. The
 * Android app's own screen gets them from here too.
 */

type Node = Record<string, unknown>;

const METHODS = ["get", "post", "patch", "put", "delete"] as const;

export type ApiEndpoint = {
  method: string;
  path: string;
  summary: string;
  operation: Node;
  /** Path-level parameters shared by all methods. */
  pathParameters: readonly unknown[];
};

export function endpointsByTag() {
  const groups = new Map<string, ApiEndpoint[]>();
  for (const [path, item] of Object.entries(openApiDocument.paths)) {
    const pathItem = item as Node;
    for (const method of METHODS) {
      const op = pathItem[method] as
        { summary?: string; tags?: readonly string[] } | undefined;
      if (!op) continue;
      const tag = op.tags?.[0] ?? "Other";
      const list = groups.get(tag) ?? [];
      list.push({
        method: method.toUpperCase(),
        path,
        summary: op.summary ?? "",
        operation: op as Node,
        pathParameters: (pathItem.parameters as unknown[] | undefined) ?? [],
      });
      groups.set(tag, list);
    }
  }
  return openApiDocument.tags
    .map((t) => ({ ...t, endpoints: groups.get(t.name) ?? [] }))
    .filter((t) => t.endpoints.length);
}
