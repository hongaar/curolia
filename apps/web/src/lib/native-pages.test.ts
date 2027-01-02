import { nativePageParams } from "@/lib/native-pages";
import { describe, expect, it } from "vitest";

describe("nativePageParams", () => {
  it("passes a text page as Markdown", async () => {
    const { title, body } = await nativePageParams("privacy");
    expect(title).toBeTruthy();
    expect(body).toContain("## ");
  });

  it("puts the address on the contact page as a link that opens a mail app", async () => {
    const { body } = await nativePageParams("contact");
    expect(body).toMatch(/\[(\S+@\S+)\]\(mailto:\1\)/);
  });

  it("describes the API's endpoints with their examples", async () => {
    const { base, groups } = await nativePageParams("developers");
    const endpoints = JSON.parse(groups!).flatMap(
      (group: { endpoints: unknown[] }) => group.endpoints,
    );
    const create = endpoints.find(
      (e: { method: string; path: string }) =>
        e.method === "POST" && e.path === "/v1/maps/{mapId}/pins",
    );
    expect(create.details.request).toContain(`curl -X POST ${base}/v1/maps/`);
    expect(create.details.body.example).toContain("Colosseum");
  });
});
