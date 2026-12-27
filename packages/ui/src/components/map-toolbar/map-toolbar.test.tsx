import { render } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { MapSystemLocationButton, MapToolbar } from "./map-toolbar";

describe("MapToolbar", () => {
  it("renders without crashing", () => {
    render(<MapToolbar />);
    expect(document.body).toBeTruthy();
  });
});

describe("MapSystemLocationButton", () => {
  it("passes on what the system button reports", () => {
    const onDenied = vi.fn();
    const onPosition = vi.fn();
    const onError = vi.fn();
    const { container } = render(
      <MapSystemLocationButton
        onDenied={onDenied}
        onPosition={onPosition}
        onError={onError}
      />,
    );
    const button = container.querySelector("os-location-button")!;
    const send = (type: string, detail: unknown) =>
      button.dispatchEvent(new CustomEvent(type, { detail }));

    send("location-grant", { granted: true });
    expect(onDenied).not.toHaveBeenCalled();
    send("location-grant", { granted: false });
    expect(onDenied).toHaveBeenCalledOnce();

    const position = { coords: { latitude: 1, longitude: 2 } };
    send("location-position", position);
    expect(onPosition).toHaveBeenCalledWith(position);

    send("location-error", { reason: "late", code: "OS-PLUG-GLOC-0010" });
    expect(onError).toHaveBeenCalledWith("OS-PLUG-GLOC-0010");
  });
});
