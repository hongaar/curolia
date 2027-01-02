import { FormDialog } from "@/components/unsaved-edits/form-dialog";
import { UnsavedEditsNavigation } from "@/components/unsaved-edits/unsaved-edits-navigation";
import { useUnsavedEdits } from "@/components/unsaved-edits/use-unsaved-edits";
import { installFirstPopState } from "@/lib/first-popstate";
import { hasUnsavedEdits } from "@/lib/unsaved-edits";
import { DialogClose, DialogContent, DialogTitle } from "@curolia/ui/dialog";
import {
  cleanup,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react";
import { useState } from "react";
import { BrowserRouter, Link, Route, Routes } from "react-router-dom";
import {
  afterEach,
  beforeAll,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vitest";

const QUESTION = "Discard your changes?";

function FormPage() {
  const [text, setText] = useState("");
  const { prompt } = useUnsavedEdits(text !== "");
  return (
    <>
      <input
        aria-label="Title"
        value={text}
        onChange={(e) => setText(e.target.value)}
      />
      <Link to="/other">Other page</Link>
      <Link to="/form?pin=1">Same page</Link>
      {prompt}
    </>
  );
}

function type(text: string) {
  fireEvent.change(screen.getByLabelText("Title"), { target: { value: text } });
}

// As in main.tsx: before the router listens.
beforeAll(installFirstPopState);
afterEach(cleanup);

describe("leaving a page with unsaved edits", () => {
  beforeEach(async () => {
    window.history.replaceState(null, "", "/start");
    render(
      <BrowserRouter>
        <UnsavedEditsNavigation>
          <Routes>
            <Route path="/start" element={<Link to="/form">Edit</Link>} />
            <Route path="/form" element={<FormPage />} />
            <Route path="/other" element={<p>The other page</p>} />
          </Routes>
        </UnsavedEditsNavigation>
      </BrowserRouter>,
    );
    fireEvent.click(screen.getByText("Edit"));
    await screen.findByLabelText("Title");
  });

  it("does not ask when nothing changed", () => {
    type("Lisbon");
    type("");
    fireEvent.click(screen.getByText("Other page"));
    expect(screen.getByText("The other page")).toBeTruthy();
  });

  it("asks before a link, and keeps the edits", async () => {
    type("Lisbon");
    fireEvent.click(screen.getByText("Other page"));
    await screen.findByText(QUESTION);
    expect(window.location.pathname).toBe("/form");
    fireEvent.click(screen.getByText("Keep editing"));
    await waitFor(() => expect(screen.queryByText(QUESTION)).toBeNull());
    expect(screen.getByLabelText<HTMLInputElement>("Title").value).toBe(
      "Lisbon",
    );
  });

  it("goes on once the edits are given up", async () => {
    type("Lisbon");
    fireEvent.click(screen.getByText("Other page"));
    fireEvent.click(await screen.findByText("Discard"));
    await screen.findByText("The other page");
    expect(hasUnsavedEdits()).toBe(false);
  });

  it("does not ask when only the query changes", () => {
    type("Lisbon");
    fireEvent.click(screen.getByText("Same page"));
    expect(screen.queryByText(QUESTION)).toBeNull();
    expect(window.location.search).toBe("?pin=1");
  });

  it("asks before the browser's back button, also a second time", async () => {
    type("Lisbon");
    window.history.back();
    await screen.findByText(QUESTION);
    expect(window.location.pathname).toBe("/form");
    fireEvent.click(screen.getByText("Keep editing"));
    await waitFor(() => expect(screen.queryByText(QUESTION)).toBeNull());

    window.history.back();
    fireEvent.click(await screen.findByText("Discard"));
    await screen.findByText("Edit");
    expect(window.location.pathname).toBe("/start");
  });

  it("has the browser ask before the tab closes", () => {
    const closes = () =>
      window.dispatchEvent(new Event("beforeunload", { cancelable: true }));
    expect(closes()).toBe(true);
    type("Lisbon");
    expect(closes()).toBe(false);
    type("");
    expect(closes()).toBe(true);
  });
});

describe("FormDialog", () => {
  const show = (dirty: boolean) => {
    const onOpenChange = vi.fn();
    render(
      <FormDialog open dirty={dirty} onOpenChange={onOpenChange}>
        <DialogContent>
          <DialogTitle>New map</DialogTitle>
          <DialogClose>Cancel</DialogClose>
        </DialogContent>
      </FormDialog>,
    );
    return onOpenChange;
  };

  it("closes at once without edits", () => {
    const onOpenChange = show(false);
    fireEvent.click(screen.getByText("Cancel"));
    expect(onOpenChange).toHaveBeenCalledWith(false);
  });

  it("asks before it closes with edits", async () => {
    const onOpenChange = show(true);
    fireEvent.click(screen.getByText("Cancel"));
    await screen.findByText(QUESTION);
    expect(onOpenChange).not.toHaveBeenCalled();
    fireEvent.click(screen.getByText("Discard"));
    expect(onOpenChange).toHaveBeenCalledWith(false);
  });
});
