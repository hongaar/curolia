import type * as React from "react";

import {
  LegalInlineLink,
  LegalList,
  LegalParagraph,
  LegalSection,
  type LegalContentProps,
} from "./legal-content";

type LinkProps = Pick<LegalContentProps, "embedded" | "onNavigate">;

type Block =
  | { kind: "heading"; text: string }
  | { kind: "paragraph"; text: string }
  | { kind: "list"; items: string[] };

/** Splits a text into headings, paragraphs and lists. */
export function markdownBlocks(markdown: string): Block[] {
  const blocks: Block[] = [];
  let afterBlank = true;
  for (const raw of markdown.split(/\r?\n/)) {
    const line = raw.trim();
    const last = blocks.at(-1);
    const heading = /^#{1,6}\s+(.+)$/.exec(line)?.[1];
    const item = /^[-*+]\s+(.+)$/.exec(line)?.[1];
    if (!line) {
      afterBlank = true;
      continue;
    }
    if (heading) {
      blocks.push({ kind: "heading", text: heading });
    } else if (item) {
      if (last?.kind === "list") last.items.push(item);
      else blocks.push({ kind: "list", items: [item] });
    } else if (!afterBlank && last?.kind === "paragraph") {
      last.text += ` ${line}`;
    } else if (!afterBlank && last?.kind === "list") {
      last.items.push(`${last.items.pop()} ${line}`);
    } else {
      blocks.push({ kind: "paragraph", text: line });
    }
    afterBlank = false;
  }
  return blocks;
}

// An escaped character, **bold**, *italic* or _italic_, or a [link](address).
const INLINE =
  /\\([\\`*_{}[\]()#+\-.!<>~|])|\*\*(.+?)\*\*|\*([^\s*](?:[^*]*[^\s*])?)\*|(?<![\p{L}\p{N}])_([^\s_](?:[^_]*[^\s_])?)_(?![\p{L}\p{N}])|\[([^[\]]+)\]\(<?([^\s()<>]+)>?\)/gu;

function inline(text: string, links: LinkProps): React.ReactNode[] {
  const nodes: React.ReactNode[] = [];
  let end = 0;
  for (const match of text.matchAll(INLINE)) {
    const [whole, escaped, bold, star, underscore, label, to] = match;
    if (match.index > end) nodes.push(text.slice(end, match.index));
    end = match.index + whole.length;
    const italic = star ?? underscore;
    if (escaped) nodes.push(escaped);
    else if (bold)
      nodes.push(<strong key={match.index}>{inline(bold, links)}</strong>);
    else if (italic)
      nodes.push(<em key={match.index}>{inline(italic, links)}</em>);
    else if (label && to)
      nodes.push(
        <LegalInlineLink key={match.index} to={to} {...links}>
          {inline(label, links)}
        </LegalInlineLink>,
      );
  }
  if (end < text.length) nodes.push(text.slice(end));
  return nodes;
}

/** One line of Markdown, without a paragraph around it. */
export function MarkdownLine({
  text = "",
  ...links
}: LinkProps & { text?: string }) {
  return <>{inline(text, links)}</>;
}

function drawBlock(block: Block, key: number, links: LinkProps) {
  if (block.kind === "list") {
    return (
      <LegalList key={key}>
        {block.items.map((item, index) => (
          <li key={index}>{inline(item, links)}</li>
        ))}
      </LegalList>
    );
  }
  return <LegalParagraph key={key}>{inline(block.text, links)}</LegalParagraph>;
}

/**
 * Draws the Markdown the content editor offers: headings, paragraphs, lists,
 * bold, italic and links. Each heading starts a section of its own.
 */
export function MarkdownText({
  text = "",
  ...links
}: LinkProps & { text?: string }) {
  const intro: Block[] = [];
  const sections: { title: string; blocks: Block[] }[] = [];
  for (const block of markdownBlocks(text)) {
    if (block.kind === "heading") {
      sections.push({ title: block.text, blocks: [] });
    } else {
      (sections.at(-1)?.blocks ?? intro).push(block);
    }
  }
  return (
    <>
      {intro.map((block, index) => drawBlock(block, index, links))}
      {sections.map((section, index) => (
        <LegalSection key={index} title={section.title}>
          {section.blocks.map((block, i) => drawBlock(block, i, links))}
        </LegalSection>
      ))}
    </>
  );
}
