import { existsSync, readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";

const root = new URL("../../../", import.meta.url);
const read = (path: string) => readFileSync(new URL(path, root), "utf8");

const config = read("packages/supabase/supabase/config.toml");
const deploy = read(".github/workflows/deploy.yml");

describe.each(["confirmation", "recovery"])("the %s email", (name) => {
  const html = read(`packages/supabase/supabase/templates/${name}.html`);

  it("has the same subject locally as in production, which uses its title", () => {
    const subject = html.match(/<title>([^<]+)<\/title>/)?.[1];
    expect(config).toContain(
      `[auth.email.template.${name}]\nsubject = "${subject}"`,
    );
  });

  it("links to the confirmation address", () => {
    expect(html).toContain('href="{{ .ConfirmationURL }}"');
  });

  it("shows pictures that the web app serves", () => {
    const pictures = [
      ...html.matchAll(/src(?:set)?="https:\/\/www\.curolia\.com\/([^"]+)"/g),
    ].map((match) => match[1]);
    expect(pictures).toHaveLength(2);
    for (const picture of pictures)
      expect(existsSync(new URL(`apps/web/public/${picture}`, root))).toBe(
        true,
      );
  });

  it("is sent to production by the deploy workflow", () => {
    expect(deploy).toContain(`mailer_templates_${name}_content`);
  });
});
