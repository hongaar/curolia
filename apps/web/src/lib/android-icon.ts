import type { PluginIconComponent } from "@curolia/plugin-contract";
import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";

/**
 * An icon as the paths the Android app draws (`lucide()` in `MapIcons.kt`): the icon is drawn
 * once here, and each of its shapes becomes an SVG path on the icon's 24 by 24 grid.
 */
export function iconPaths(Icon: PluginIconComponent): string[] {
  return svgPaths(renderToStaticMarkup(createElement(Icon)));
}

/** The shapes of an SVG drawing as path data, in the order they are drawn. */
export function svgPaths(svg: string): string[] {
  const paths: string[] = [];
  for (const [, tag, rest] of svg.matchAll(
    /<(path|circle|ellipse|rect|line|polyline|polygon)\b([^>]*)>/g,
  )) {
    const text = (name: string) =>
      new RegExp(`(?:^|\\s)${name}="([^"]*)"`).exec(rest!)?.[1];
    const number = (name: string) => Number(text(name) ?? 0);
    const path = shapePath(tag!, text, number);
    if (path) paths.push(path);
  }
  return paths;
}

function shapePath(
  tag: string,
  text: (name: string) => string | undefined,
  number: (name: string) => number,
): string | undefined {
  switch (tag) {
    case "path":
      return text("d");
    case "circle":
      return ellipse(number("cx"), number("cy"), number("r"), number("r"));
    case "ellipse":
      return ellipse(number("cx"), number("cy"), number("rx"), number("ry"));
    case "line":
      return `M${number("x1")} ${number("y1")}L${number("x2")} ${number("y2")}`;
    case "polyline":
    case "polygon": {
      const points = (text("points") ?? "").trim().split(/[\s,]+/);
      if (points.length < 4) return undefined;
      const lines = [];
      for (let i = 0; i + 1 < points.length; i += 2) {
        lines.push(`${i === 0 ? "M" : "L"}${points[i]} ${points[i + 1]}`);
      }
      return lines.join("") + (tag === "polygon" ? "Z" : "");
    }
    case "rect": {
      const [x, y, w, h] = [
        number("x"),
        number("y"),
        number("width"),
        number("height"),
      ];
      const rx = Math.min(number(text("rx") ? "rx" : "ry"), w / 2);
      const ry = Math.min(number(text("ry") ? "ry" : "rx"), h / 2);
      if (rx === 0 || ry === 0) return `M${x} ${y}h${w}v${h}h${-w}Z`;
      const corner = (dx: number, dy: number) =>
        `a${rx} ${ry} 0 0 1 ${dx} ${dy}`;
      return (
        `M${x + rx} ${y}h${w - 2 * rx}${corner(rx, ry)}v${h - 2 * ry}` +
        `${corner(-rx, ry)}h${2 * rx - w}${corner(-rx, -ry)}v${2 * ry - h}${corner(rx, -ry)}Z`
      );
    }
  }
  return undefined;
}

function ellipse(cx: number, cy: number, rx: number, ry: number): string {
  return `M${cx - rx} ${cy}a${rx} ${ry} 0 1 0 ${2 * rx} 0a${rx} ${ry} 0 1 0 ${-2 * rx} 0Z`;
}
