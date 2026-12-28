import {
  openCollapsedToolbar,
  usePublishToolbarScroll,
  useToolbarScrollState,
} from "@/lib/toolbar-scroll-state";
import { act, fireEvent, render, screen } from "@testing-library/react";
import { useRef } from "react";
import { expect, it } from "vitest";

function Page() {
  const ref = useRef<HTMLDivElement>(null);
  usePublishToolbarScroll(ref);
  return <div ref={ref} data-testid="scroll" />;
}

function State() {
  return <output>{useToolbarScrollState()}</output>;
}

function scrollTo(top: number) {
  const el = screen.getByTestId("scroll");
  el.scrollTop = top;
  fireEvent.scroll(el);
}

it("collapses on scroll, opens on demand and collapses again", () => {
  const { rerender } = render(
    <>
      <Page />
      <State />
    </>,
  );
  const state = () => screen.getByRole("status").textContent;
  expect(state()).toBe("top");

  act(() => openCollapsedToolbar());
  expect(state()).toBe("top");

  scrollTo(300);
  expect(state()).toBe("collapsed");

  act(() => openCollapsedToolbar());
  expect(state()).toBe("open");
  scrollTo(320);
  expect(state()).toBe("open");
  scrollTo(400);
  expect(state()).toBe("collapsed");

  scrollTo(0);
  expect(state()).toBe("top");

  scrollTo(300);
  rerender(<State />);
  expect(state()).toBe("top");
});
