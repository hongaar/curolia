import { Bike, Coffee } from "lucide-react";
import { describe, expect, it } from "vitest";

import { iconPaths, svgPaths } from "./android-icon";

describe("svgPaths", () => {
  it("keeps a path as it is", () => {
    expect(svgPaths('<svg><path d="M2 12h3"/></svg>')).toEqual(["M2 12h3"]);
  });

  it("draws a circle as two arcs", () => {
    expect(svgPaths('<svg><circle cx="12" cy="12" r="3"/></svg>')).toEqual([
      "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0Z",
    ]);
  });

  it("draws lines, corners and rounded corners", () => {
    expect(
      svgPaths(
        '<svg><line x1="1" y1="2" x2="3" y2="4"/><rect x="2" y="4" width="10" height="6"/>' +
          '<rect x="2" y="4" width="10" height="6" rx="2"/><polyline points="1,2 3,4 5,6"/></svg>',
      ),
    ).toEqual([
      "M1 2L3 4",
      "M2 4h10v6h-10Z",
      "M4 4h6a2 2 0 0 1 2 2v2a2 2 0 0 1 -2 2h-6a2 2 0 0 1 -2 -2v-2a2 2 0 0 1 2 -2Z",
      "M1 2L3 4L5 6",
    ]);
  });
});

describe("iconPaths", () => {
  it("gives every shape of an icon", () => {
    expect(iconPaths(Coffee).length).toBeGreaterThan(2);
    // The wheels are circles in the icon's own drawing.
    expect(
      iconPaths(Bike).filter((path) => path.includes("a")).length,
    ).toBeGreaterThanOrEqual(3);
  });
});
