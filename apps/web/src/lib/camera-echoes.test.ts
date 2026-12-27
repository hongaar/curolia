import { CameraEchoes } from "@/lib/camera-echoes";
import { describe, expect, it } from "vitest";

describe("CameraEchoes", () => {
  it("recognizes an older report after the map moved on", () => {
    const echoes = new CameraEchoes();
    echoes.report("zoom 15");
    echoes.report("zoom 14");
    echoes.report("zoom 13");

    expect(echoes.consume("zoom 14")).toBe(true);
    expect(echoes.consume("zoom 13")).toBe(true);
  });

  it("does not claim a camera the map never reported", () => {
    const echoes = new CameraEchoes();
    echoes.report("a");
    expect(echoes.consume("b")).toBe(false);
  });

  it("treats a camera as outside navigation once a newer one came back", () => {
    const echoes = new CameraEchoes();
    echoes.report("a");
    echoes.report("b");
    expect(echoes.consume("b")).toBe(true);
    expect(echoes.consume("a")).toBe(false);
  });
});
